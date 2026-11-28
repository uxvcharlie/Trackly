-- Trackly: tabla del respaldo en la nube (Supabase)
-- Se corre una vez en el SQL Editor del proyecto de Supabase.

create table public.respaldo_movimientos (
    id          bigint generated always as identity primary key,
    id_local    integer not null,             -- id del movimiento en bdtrackly
    correo      text not null,                -- usuario de Trackly que hizo el respaldo
    mes         text not null,                -- formato YYYY-MM
    fecha       date not null,
    tipo        text not null check (tipo in ('GASTO', 'INGRESO')),
    categoria   text not null,
    monto       numeric(10,2) not null check (monto > 0),
    nota        text,
    creado      timestamptz not null default now(),
    unique (correo, id_local)                 -- si se respalda dos veces, se actualiza en vez de repetirse
);

create index idx_respaldo_correo_mes on public.respaldo_movimientos (correo, mes);

-- Los proyectos nuevos de Supabase ya no le dan permisos a anon sobre tablas nuevas:
-- sin esto la API responde 401 "permission denied for table respaldo_movimientos"
grant select, insert, update on public.respaldo_movimientos to anon;

alter table public.respaldo_movimientos enable row level security;

-- Proyecto académico: la app entra con la key anon, por eso estas políticas son para el rol anon.
-- En producción se usaría Supabase Auth y cada política filtraría por auth.uid().
create policy "anon puede respaldar"
    on public.respaldo_movimientos for insert
    to anon
    with check (true);

create policy "anon puede leer respaldos"
    on public.respaldo_movimientos for select
    to anon
    using (true);

-- El upsert (respaldar dos veces el mismo movimiento) también necesita permiso de update
create policy "anon puede actualizar su respaldo"
    on public.respaldo_movimientos for update
    to anon
    using (true)
    with check (true);
