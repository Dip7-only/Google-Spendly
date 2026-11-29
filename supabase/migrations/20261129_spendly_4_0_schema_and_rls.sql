-- ============================================================================
-- SPENDLY 4.0 — Supabase PostgreSQL Schema, Indexes, RLS Policies & Account RPC
-- Safe, idempotent migration script. Does NOT drop or delete existing tables.
-- ============================================================================

create extension if not exists "pgcrypto";

-- Helper trigger function to maintain updated_at automatically on server writes
create or replace function public.spendly_set_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at = timezone('utc', now());
    return new;
end;
$$;

-- ----------------------------------------------------------------------------
-- 1. profiles
-- ----------------------------------------------------------------------------
create table if not exists public.profiles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    email text not null,
    full_name text not null default '',
    avatar_url text not null default '',
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

-- ----------------------------------------------------------------------------
-- 2. wallets
-- ----------------------------------------------------------------------------
create table if not exists public.wallets (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    name text not null,
    wallet_type text not null default 'BANK',
    opening_balance_minor bigint not null default 0,
    low_balance_alert_minor bigint not null default 0,
    color_hex bigint not null default 4278244991,
    icon_key text not null default 'account_balance',
    is_default boolean not null default false,
    is_archived boolean not null default false,
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_wallets_user_updated on public.wallets (user_id, updated_at desc);

-- ----------------------------------------------------------------------------
-- 3. categories
-- ----------------------------------------------------------------------------
create table if not exists public.categories (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    name text not null,
    tx_type text not null check (tx_type in ('EXPENSE', 'INCOME')),
    icon_key text not null default 'category',
    color_hex bigint not null default 4288062886,
    is_default boolean not null default false,
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_categories_user_updated on public.categories (user_id, updated_at desc);

-- ----------------------------------------------------------------------------
-- 4. transactions
-- ----------------------------------------------------------------------------
create table if not exists public.transactions (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    tx_type text not null check (tx_type in ('EXPENSE', 'INCOME')),
    amount_minor bigint not null check (amount_minor >= 0),
    category_sync_uuid uuid null,
    category_name text not null default 'Other',
    wallet_sync_uuid uuid null,
    wallet_name text not null default 'Primary Bank',
    member_name text not null default 'Me',
    payment_method text not null default 'OTHER',
    note text not null default '',
    date_epoch_day bigint not null,
    import_hash text null,
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_transactions_user_date on public.transactions (user_id, date_epoch_day desc);
create index if not exists idx_transactions_user_updated on public.transactions (user_id, updated_at desc);
create unique index if not exists idx_transactions_user_import_hash
    on public.transactions (user_id, import_hash) where import_hash is not null and deleted_at is null;

-- ----------------------------------------------------------------------------
-- 5. budgets
-- ----------------------------------------------------------------------------
create table if not exists public.budgets (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    month_key text not null,
    category_sync_uuid uuid null,
    category_name text null,
    limit_minor bigint not null check (limit_minor >= 0),
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_budgets_user_month on public.budgets (user_id, month_key);

-- ----------------------------------------------------------------------------
-- 6. savings_goals
-- ----------------------------------------------------------------------------
create table if not exists public.savings_goals (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    title text not null,
    target_minor bigint not null check (target_minor >= 0),
    saved_minor bigint not null default 0 check (saved_minor >= 0),
    monthly_target_minor bigint not null default 0,
    target_date_epoch_day bigint null,
    is_emergency_fund boolean not null default false,
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_savings_goals_user_updated on public.savings_goals (user_id, updated_at desc);

-- ----------------------------------------------------------------------------
-- 7. emi_records
-- ----------------------------------------------------------------------------
create table if not exists public.emi_records (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    name text not null,
    lender_name text not null default '',
    principal_minor bigint not null check (principal_minor >= 0),
    annual_interest_rate_percent double precision not null default 0,
    emi_amount_minor bigint not null check (emi_amount_minor >= 0),
    tenure_months integer not null check (tenure_months > 0),
    paid_installments integer not null default 0,
    start_date_epoch_day bigint not null,
    due_day_of_month integer not null default 5,
    total_prepaid_minor bigint not null default 0,
    is_completed boolean not null default false,
    notes text not null default '',
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_emi_records_user_updated on public.emi_records (user_id, updated_at desc);

-- ----------------------------------------------------------------------------
-- 8. subscriptions
-- ----------------------------------------------------------------------------
create table if not exists public.subscriptions (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    name text not null,
    amount_minor bigint not null check (amount_minor >= 0),
    billing_cycle text not null default 'MONTHLY',
    next_renewal_epoch_day bigint not null,
    is_active boolean not null default true,
    reminder_days_before integer not null default 3,
    notes text not null default '',
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_subscriptions_user_updated on public.subscriptions (user_id, updated_at desc);

-- ----------------------------------------------------------------------------
-- 9. recurring_transactions (Recurring Bills & Schedules)
-- ----------------------------------------------------------------------------
create table if not exists public.recurring_transactions (
    sync_uuid uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    name text not null,
    bill_type text not null default 'OTHER',
    amount_minor bigint not null check (amount_minor >= 0),
    frequency text not null default 'MONTHLY',
    next_due_epoch_day bigint not null,
    last_paid_epoch_day bigint null,
    reminder_days_before integer not null default 3,
    is_active boolean not null default true,
    notes text not null default '',
    sync_version bigint not null default 1,
    deleted_at timestamptz null,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now()),
    primary key (user_id, sync_uuid)
);
create index if not exists idx_recurring_tx_user_updated on public.recurring_transactions (user_id, updated_at desc);

-- ----------------------------------------------------------------------------
-- 10. user_settings
-- ----------------------------------------------------------------------------
create table if not exists public.user_settings (
    user_id uuid primary key references auth.users(id) on delete cascade,
    currency_code text not null default 'INR',
    theme_preference text not null default 'DARK',
    app_language text not null default 'ENGLISH',
    default_monthly_budget_minor bigint not null default 0,
    budget_alert_threshold_percent integer not null default 80,
    auto_lock_timeout_seconds integer not null default 0,
    auto_backup_enabled boolean not null default true,
    sync_version bigint not null default 1,
    updated_at timestamptz not null default timezone('utc', now())
);

-- ----------------------------------------------------------------------------
-- 11. sync_metadata
-- ----------------------------------------------------------------------------
create table if not exists public.sync_metadata (
    user_id uuid primary key references auth.users(id) on delete cascade,
    last_sync_at timestamptz not null default timezone('utc', now()),
    last_device_id text not null default '',
    total_records_synced integer not null default 0,
    schema_version integer not null default 4,
    updated_at timestamptz not null default timezone('utc', now())
);

-- ----------------------------------------------------------------------------
-- 12. cloud_backups (Encrypted full-account snapshots for restore after reinstall)
-- ----------------------------------------------------------------------------
create table if not exists public.cloud_backups (
    backup_id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    schema_version integer not null default 4,
    encrypted_payload text not null,
    payload_sha256 text not null,
    record_count integer not null default 0,
    is_automatic boolean not null default false,
    created_at timestamptz not null default timezone('utc', now())
);
create index if not exists idx_cloud_backups_user_created on public.cloud_backups (user_id, created_at desc);

-- ============================================================================
-- ROW LEVEL SECURITY (RLS) — STRICT PER-USER ISOLATION ON EVERY TABLE
-- ============================================================================

alter table public.profiles enable row level security;
alter table public.wallets enable row level security;
alter table public.categories enable row level security;
alter table public.transactions enable row level security;
alter table public.budgets enable row level security;
alter table public.savings_goals enable row level security;
alter table public.emi_records enable row level security;
alter table public.subscriptions enable row level security;
alter table public.recurring_transactions enable row level security;
alter table public.user_settings enable row level security;
alter table public.sync_metadata enable row level security;
alter table public.cloud_backups enable row level security;

-- Helper block to safely create strict owner-only CRUD policies
do $$
declare
    tbl text;
begin
    foreach tbl in array array[
        'profiles',
        'wallets',
        'categories',
        'transactions',
        'budgets',
        'savings_goals',
        'emi_records',
        'subscriptions',
        'recurring_transactions',
        'user_settings',
        'sync_metadata',
        'cloud_backups'
    ]
    loop
        execute format('drop policy if exists "owner_select_%I" on public.%I;', tbl, tbl);
        execute format('create policy "owner_select_%I" on public.%I for select using (auth.uid() = user_id);', tbl, tbl);

        execute format('drop policy if exists "owner_insert_%I" on public.%I;', tbl, tbl);
        execute format('create policy "owner_insert_%I" on public.%I for insert with check (auth.uid() = user_id);', tbl, tbl);

        execute format('drop policy if exists "owner_update_%I" on public.%I;', tbl, tbl);
        execute format('create policy "owner_update_%I" on public.%I for update using (auth.uid() = user_id) with check (auth.uid() = user_id);', tbl, tbl);

        execute format('drop policy if exists "owner_delete_%I" on public.%I;', tbl, tbl);
        execute format('create policy "owner_delete_%I" on public.%I for delete using (auth.uid() = user_id);', tbl, tbl);
    end loop;
end $$;

-- ============================================================================
-- SECURE ACCOUNT DELETION RPC (Callable only by the authenticated owner)
-- Deletes all user-owned records and the auth.users row atomically.
-- ============================================================================
create or replace function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    caller_id uuid := auth.uid();
begin
    if caller_id is null then
        raise exception 'Not authenticated';
    end if;

    delete from public.cloud_backups where user_id = caller_id;
    delete from public.sync_metadata where user_id = caller_id;
    delete from public.user_settings where user_id = caller_id;
    delete from public.recurring_transactions where user_id = caller_id;
    delete from public.subscriptions where user_id = caller_id;
    delete from public.emi_records where user_id = caller_id;
    delete from public.savings_goals where user_id = caller_id;
    delete from public.budgets where user_id = caller_id;
    delete from public.transactions where user_id = caller_id;
    delete from public.categories where user_id = caller_id;
    delete from public.wallets where user_id = caller_id;
    delete from public.profiles where user_id = caller_id;
    delete from auth.users where id = caller_id;
end;
$$;

revoke all on function public.delete_my_account() from public;
grant execute on function public.delete_my_account() to authenticated;
