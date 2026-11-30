-- Lab 12: the task-management API that the testing lab exercises at every level of the pyramid.
create table tasks (
    id         bigserial    primary key,
    title      varchar(120) not null,
    completed  boolean      not null default false,
    created_at timestamp    not null default now()
);

-- the custom repository query findByCompleted(...) filters on this column
create index idx_tasks_completed on tasks (completed);
