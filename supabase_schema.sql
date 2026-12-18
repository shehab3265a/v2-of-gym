-- FitPulse / Gym Tracker — Supabase PostgreSQL Schema & Row Level Security (RLS)
-- Run this entire script inside the Supabase SQL Editor (Dashboard -> SQL Editor -> New Query).

-- Enable UUID helper if not already enabled
create extension if not exists pgcrypto;

-- 1. Exercises
create table if not exists public.exercises (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    name text not null,
    muscle_group text not null,
    is_custom boolean not null default false,
    default_sets integer not null default 3,
    default_reps integer not null default 12,
    default_weight_kg double precision not null default 20.0,
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false
);

-- 2. Workouts
create table if not exists public.workouts (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    date text not null,
    title text,
    notes text,
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false,
    constraint workouts_user_date_unique unique (user_id, date)
);

-- 3. Workout Sets
create table if not exists public.workout_sets (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    workout_id uuid references public.workouts(id) on delete cascade not null,
    exercise_id uuid references public.exercises(id) on delete cascade not null,
    set_number integer not null,
    weight_kg double precision not null,
    reps integer not null,
    is_done boolean not null default false,
    set_type text not null default 'normal',
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false
);

-- 4. Packages
create table if not exists public.packages (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    name text not null,
    description text,
    is_preset boolean not null default false,
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false
);

-- 5. Package Items
create table if not exists public.package_items (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    package_id uuid references public.packages(id) on delete cascade not null,
    exercise_id uuid references public.exercises(id) on delete cascade not null,
    sets integer not null,
    reps integer not null,
    weight_kg double precision not null,
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false
);

-- 6. Rest Days
create table if not exists public.rest_days (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    date text not null,
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false,
    constraint rest_days_user_date_unique unique (user_id, date)
);

-- 7. Body Measurements
create table if not exists public.body_measurements (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references auth.users(id) on delete cascade not null,
    recorded_at_millis bigint not null,
    date_iso text not null,
    weight_kg double precision not null,
    body_fat_percent double precision not null,
    muscle_mass_kg double precision,
    height_cm double precision,
    chest_cm double precision,
    waist_cm double precision,
    arm_cm double precision,
    thigh_cm double precision,
    notes text,
    updated_at timestamptz not null default now(),
    is_deleted boolean not null default false
);

-- Sync Indexes on (user_id, updated_at)
create index if not exists idx_exercises_user_updated on public.exercises (user_id, updated_at);
create index if not exists idx_workouts_user_updated on public.workouts (user_id, updated_at);
create index if not exists idx_workout_sets_user_updated on public.workout_sets (user_id, updated_at);
create index if not exists idx_packages_user_updated on public.packages (user_id, updated_at);
create index if not exists idx_package_items_user_updated on public.package_items (user_id, updated_at);
create index if not exists idx_rest_days_user_updated on public.rest_days (user_id, updated_at);
create index if not exists idx_body_measurements_user_updated on public.body_measurements (user_id, updated_at);

-- Helpful Foreign Key Indexes
create index if not exists idx_workout_sets_workout_id on public.workout_sets (workout_id);
create index if not exists idx_workout_sets_exercise_id on public.workout_sets (exercise_id);
create index if not exists idx_package_items_package_id on public.package_items (package_id);
create index if not exists idx_package_items_exercise_id on public.package_items (exercise_id);

-- Enable Row Level Security (RLS) on all 7 tables
alter table public.exercises enable row level security;
alter table public.workouts enable row level security;
alter table public.workout_sets enable row level security;
alter table public.packages enable row level security;
alter table public.package_items enable row level security;
alter table public.rest_days enable row level security;
alter table public.body_measurements enable row level security;

-- Strict Per-User Policies (SELECT, INSERT, UPDATE, DELETE)
-- exercises
drop policy if exists "exercises_select_own" on public.exercises;
create policy "exercises_select_own" on public.exercises for select using (auth.uid() = user_id);
drop policy if exists "exercises_insert_own" on public.exercises;
create policy "exercises_insert_own" on public.exercises for insert with check (auth.uid() = user_id);
drop policy if exists "exercises_update_own" on public.exercises;
create policy "exercises_update_own" on public.exercises for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "exercises_delete_own" on public.exercises;
create policy "exercises_delete_own" on public.exercises for delete using (auth.uid() = user_id);

-- workouts
drop policy if exists "workouts_select_own" on public.workouts;
create policy "workouts_select_own" on public.workouts for select using (auth.uid() = user_id);
drop policy if exists "workouts_insert_own" on public.workouts;
create policy "workouts_insert_own" on public.workouts for insert with check (auth.uid() = user_id);
drop policy if exists "workouts_update_own" on public.workouts;
create policy "workouts_update_own" on public.workouts for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "workouts_delete_own" on public.workouts;
create policy "workouts_delete_own" on public.workouts for delete using (auth.uid() = user_id);

-- workout_sets
drop policy if exists "workout_sets_select_own" on public.workout_sets;
create policy "workout_sets_select_own" on public.workout_sets for select using (auth.uid() = user_id);
drop policy if exists "workout_sets_insert_own" on public.workout_sets;
create policy "workout_sets_insert_own" on public.workout_sets for insert with check (auth.uid() = user_id);
drop policy if exists "workout_sets_update_own" on public.workout_sets;
create policy "workout_sets_update_own" on public.workout_sets for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "workout_sets_delete_own" on public.workout_sets;
create policy "workout_sets_delete_own" on public.workout_sets for delete using (auth.uid() = user_id);

-- packages
drop policy if exists "packages_select_own" on public.packages;
create policy "packages_select_own" on public.packages for select using (auth.uid() = user_id);
drop policy if exists "packages_insert_own" on public.packages;
create policy "packages_insert_own" on public.packages for insert with check (auth.uid() = user_id);
drop policy if exists "packages_update_own" on public.packages;
create policy "packages_update_own" on public.packages for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "packages_delete_own" on public.packages;
create policy "packages_delete_own" on public.packages for delete using (auth.uid() = user_id);

-- package_items
drop policy if exists "package_items_select_own" on public.package_items;
create policy "package_items_select_own" on public.package_items for select using (auth.uid() = user_id);
drop policy if exists "package_items_insert_own" on public.package_items;
create policy "package_items_insert_own" on public.package_items for insert with check (auth.uid() = user_id);
drop policy if exists "package_items_update_own" on public.package_items;
create policy "package_items_update_own" on public.package_items for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "package_items_delete_own" on public.package_items;
create policy "package_items_delete_own" on public.package_items for delete using (auth.uid() = user_id);

-- rest_days
drop policy if exists "rest_days_select_own" on public.rest_days;
create policy "rest_days_select_own" on public.rest_days for select using (auth.uid() = user_id);
drop policy if exists "rest_days_insert_own" on public.rest_days;
create policy "rest_days_insert_own" on public.rest_days for insert with check (auth.uid() = user_id);
drop policy if exists "rest_days_update_own" on public.rest_days;
create policy "rest_days_update_own" on public.rest_days for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "rest_days_delete_own" on public.rest_days;
create policy "rest_days_delete_own" on public.rest_days for delete using (auth.uid() = user_id);

-- body_measurements
drop policy if exists "body_measurements_select_own" on public.body_measurements;
create policy "body_measurements_select_own" on public.body_measurements for select using (auth.uid() = user_id);
drop policy if exists "body_measurements_insert_own" on public.body_measurements;
create policy "body_measurements_insert_own" on public.body_measurements for insert with check (auth.uid() = user_id);
drop policy if exists "body_measurements_update_own" on public.body_measurements;
create policy "body_measurements_update_own" on public.body_measurements for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "body_measurements_delete_own" on public.body_measurements;
create policy "body_measurements_delete_own" on public.body_measurements for delete using (auth.uid() = user_id);

-- 8. User Profiles
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    full_name text not null,
    username text not null,
    updated_at timestamptz not null default now()
);

create unique index if not exists idx_profiles_username_lower on public.profiles (lower(username));

alter table public.profiles enable row level security;

drop policy if exists "profiles_select_own" on public.profiles;
create policy "profiles_select_own" on public.profiles for select using (auth.uid() = id);
drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles for insert with check (auth.uid() = id);
drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles for update using (auth.uid() = id) with check (auth.uid() = id);
drop policy if exists "profiles_delete_own" on public.profiles;
create policy "profiles_delete_own" on public.profiles for delete using (auth.uid() = id);

create or replace function public.handle_new_user_profile()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    meta_full_name text;
    meta_username text;
begin
    meta_full_name := coalesce(
        nullif(trim(new.raw_user_meta_data->>'full_name'), ''),
        split_part(coalesce(new.email, 'User'), '@', 1)
    );
    meta_username := coalesce(
        nullif(trim(new.raw_user_meta_data->>'username'), ''),
        'user_' || substr(replace(new.id::text, '-', ''), 1, 8)
    );

    insert into public.profiles (id, full_name, username, updated_at)
    values (new.id, meta_full_name, meta_username, now())
    on conflict (id) do update
        set full_name = excluded.full_name,
            username = excluded.username,
            updated_at = now();

    return new;
end;
$$;

drop trigger if exists on_auth_user_created_profile on auth.users;
create trigger on_auth_user_created_profile
    after insert on auth.users
    for each row execute procedure public.handle_new_user_profile();

create or replace function public.is_username_available(candidate text)
returns boolean
language sql
security definer
set search_path = public
as $$
    select not exists (
        select 1 from public.profiles where lower(username) = lower(trim(candidate))
    );
$$;

grant execute on function public.is_username_available(text) to anon, authenticated;

