package korrekt

/*
 * Every mutable object has exactly one owner, and everybody else can only borrow it for a while. The source says which of them
 * happens, and the compiler plugin checks it:
 *
 *   @Borrow      looks at an object and leaves it where it is
 *   @Exclusive   may change it as well, and nobody else can use it in the meantime
 *   @Unique      takes it over: it may be changed, kept or returned, and the old owner can no longer use it
 *
 * On a parameter: what the function does with it. One of the three is required. On a member or extension function: the same for `this`.
 * On an argument: `inc(@Exclusive a)`. Without a marker, the object is handed over.
 * On a local variable: `@Borrow val x = box.item`. Without a marker, the variable takes the object over.
 *
 * Mutable objects are those of classes with a `var`, and of classes that contain such objects. Nothing else is marked, and nothing in contracts.
 */

/** Looks at an object that belongs to somebody else. */
@Target(AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FUNCTION, AnnotationTarget.LOCAL_VARIABLE, AnnotationTarget.EXPRESSION)
@Retention(AnnotationRetention.SOURCE)
@MustBeDocumented
public annotation class Borrow

/** Borrows an object in order to change it. Its owner gets it back afterwards. */
@Target(AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FUNCTION, AnnotationTarget.LOCAL_VARIABLE, AnnotationTarget.EXPRESSION)
@Retention(AnnotationRetention.SOURCE)
@MustBeDocumented
public annotation class Exclusive

/** Takes over an object, so the caller can no longer use it. */
@Target(AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.SOURCE)
@MustBeDocumented
public annotation class Unique
