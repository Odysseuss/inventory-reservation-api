create table item (
    id uuid not null,
    name varchar(255) not null,
    available_quantity integer not null CONSTRAINT non_negative_quantity CHECK (available_quantity >= 0),
    primary key (id)
);