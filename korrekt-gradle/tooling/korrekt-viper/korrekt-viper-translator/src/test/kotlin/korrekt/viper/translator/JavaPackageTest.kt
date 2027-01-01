package korrekt.viper.translator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The package of a Java file, as the Java compiler reads it: `classesStandAlone` goes by it, and a declaration that is read here
 * in another way than by Java is a class in the place of another one that nobody notices.
 */
class JavaPackageTest {
    private val b = "\\" // one backslash

    @Test fun `the package is the name behind the word, with or without space and comments in it`() {
        assertEquals("kotlin.jvm.internal", javaPackage("package kotlin.jvm.internal;\npublic class Intrinsics {}\n"))
        assertEquals("kotlin.jvm.internal", javaPackage("/* the head */\n@Deprecated package kotlin . jvm\n\t. /* here */ internal // end\n;\nclass A {}"))
        assertEquals("bank.core", javaPackage("package bank.core;class CoreKt{}"))
        assertEquals("a.b\$c._d.é", javaPackage("package a.b\$c._d.é;"))
    }

    @Test fun `a file without the word has no package`() {
        assertEquals("", javaPackage("public class A { int packages; String s = \"package kotlin;\"; }"))
        assertEquals("", javaPackage("// package kotlin;\n/* package kotlin; */\nclass A { char c = '\"'; String t = \"\"\"\n  package kotlin;\n  \"\"\"; }"))
        assertEquals("", javaPackage("class A { int mypackage, package2, \$package, _package; }"))
        assertEquals("", javaPackage(""))
    }

    @Test fun `what a comment or a string says is no package, and the code behind it is read`() {
        assertEquals("kotlin", javaPackage("// package other;\npackage kotlin;"))
        assertEquals("kotlin", javaPackage("/* package other; */ package kotlin;"))
        assertEquals("kotlin", javaPackage("/* a \" in a comment */ package kotlin;"))
        assertEquals("kotlin", javaPackage("// it's a comment\npackage kotlin;"))
        // A string does not end at a quote behind a backslash, and it does end behind two backslashes.
        assertEquals("", javaPackage("class A { String s = \"$b\" package kotlin; $b\"\"; }"))
        assertEquals("kotlin", javaPackage("@A(\"$b$b\") package kotlin; @interface A { String value(); }"))
    }

    @Test fun `an escape is read as the Java compiler reads it`() {
        assertEquals("kotlin", javaPackage("${b}u0070ackage kotlin;"))
        assertEquals("kotlin", javaPackage("package ${b}uuu006botlin;"))
        assertEquals("kotlin", javaPackage("package kotlin${b}u003b"))
        // The escape of a line break ends a comment.
        assertEquals("kotlin", javaPackage("// a comment ${b}u000a package kotlin;"))
        // The escape of a quote ends a string, and the escape of a star and a slash end a comment.
        assertEquals("kotlin", javaPackage("@A(${b}u0022x${b}u0022) package kotlin;"))
        assertEquals("kotlin", javaPackage("/* ${b}u002a${b}u002f package kotlin;"))
        // Two backslashes are no start of an escape, three are.
        assertEquals("", javaPackage("class A { String s = \"$b${b}u0022 package kotlin; \"; }"))
        assertEquals("kotlin", javaPackage("class A { String s = \"$b$b${b}u0022; } package kotlin; "))
        // A backslash that an escape makes starts no escape.
        assertEquals("", javaPackage("// ${b}u005cu000a package kotlin;"))
    }

    @Test fun `what cannot be read with certainty has no answer`() {
        assertNull(javaPackage("${b}u00zz package kotlin;"), "an escape that is none")
        assertNull(javaPackage("${b}u00"), "an escape that ends too early")
        assertNull(javaPackage("/* no end\npackage kotlin;"), "a comment without an end")
        assertNull(javaPackage("class A { String s = \"no end\n package kotlin;"), "a string without an end")
        assertNull(javaPackage("package kotlin"), "no semicolon")
        assertNull(javaPackage("package ;"), "no name")
        assertNull(javaPackage("package a..b;"), "an empty part")
        assertNull(javaPackage("package 1a;"), "a part that begins with a digit")
        assertNull(javaPackage("package a-b;"), "a character that is no letter of a name")
        // Java passes over these characters inside of a word: `pack<U+200B>age` is the word `package` for it.
        assertNull(javaPackage("pack\u200Bage kotlin;"), "a character that Java passes over, in the word")
        assertNull(javaPackage("package ko\u200Btlin;"), "a character that Java passes over, in the name")
        assertNull(javaPackage("pack\u0001age kotlin;"), "a control character that Java passes over")
        assertNull(javaPackage("pack${b}u200bage kotlin;"), "the same, written as an escape")
        assertNull(javaPackage("p\u0000ackage kotlin;"), "a file in an encoding with two bytes for a letter")
    }

    @Test fun `a longer name that ends with the word is no package`() {
        // `€` and `‿` can be in a Java name, so these are names of types, and `foo` is a field.
        assertEquals("", javaPackage("class A { €package foo; }"))
        assertEquals("", javaPackage("class A { package‿ foo; }"))
        assertEquals("kotlin", javaPackage("package kotlin; class A { €package foo; }"))
    }
}
