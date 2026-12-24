create table account (
    id        varchar(34) primary key,
    currency  varchar(3) not null,
    balance   bigint     not null,
    overdraft bigint     not null,
    frozen    boolean    not null
);
create table transfer (
    id        bigint generated always as identity primary key,
    sender    varchar(34) not null references account (id),
    recipient varchar(34) not null references account (id),
    amount    bigint      not null,
    fee       bigint      not null,
    booked_on date        not null
);
