-- Lab 13, variant 7: reviews of a book. forBook(bookId) is the cached read; moderation runs asynchronously
-- and moves a review from PENDING to APPROVED or REJECTED.
create table reviews (
    id         bigserial     primary key,
    book_id    bigint        not null constraint fk_reviews_book references book on delete cascade,
    reviewer   varchar(80)   not null,
    rating     smallint      not null check (rating between 1 and 5),
    body       varchar(1000) not null,
    status     varchar(20)   not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    created_at timestamp     not null default now()
);

create index idx_reviews_book on reviews (book_id);
