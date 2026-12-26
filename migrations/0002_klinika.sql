-- Klinika Dentare: pacientë, dentistë, shërbime, termine, llogari.
-- Të njëjtat rregulla si moduli Java (ndërrime, e diela, mbivendosje, fshirje).

create table if not exists patients (
  id         serial primary key,
  first_name text not null,
  last_name  text not null,
  phone      text not null,
  email      text not null default ''
);

create table if not exists dentists (
  id             serial primary key,
  first_name     text not null,
  last_name      text not null,
  specialization text not null default '',
  shift          text not null check (shift in ('PARADITE', 'PASDITE'))
);

create table if not exists services (
  id           serial primary key,
  name         text not null,
  duration_min integer not null check (duration_min > 0),
  price_euro   numeric(10, 2) not null check (price_euro >= 0),
  description  text not null default ''
);

create table if not exists appointments (
  id           serial primary key,
  patient_id   integer not null references patients (id),
  dentist_id   integer not null references dentists (id),
  service_id   integer not null references services (id),
  appt_date    date not null,
  start_time   text not null,
  mode         text not null check (mode in ('NE_KLINIKE', 'ONLINE')),
  status       text not null check (status in ('REZERVUAR', 'ANULUAR', 'PERFUNDUAR', 'FSHIRE')),
  note         text not null default '',
  code         text not null unique
);

create index if not exists appointments_date_idx on appointments (appt_date);
create index if not exists appointments_status_idx on appointments (status);

create table if not exists users (
  id            serial primary key,
  full_name     text not null,
  username      text not null,
  password_hash text not null,
  email         text not null default '',
  role          text not null check (role in ('RECEPSIONIST', 'PACIENT')),
  patient_id    integer references patients (id)
);

create unique index if not exists users_username_lower_idx on users (lower(username));
create unique index if not exists users_email_lower_idx on users (lower(email)) where email <> '';

create table if not exists sessions (
  token      text primary key,
  user_id    integer not null references users (id) on delete cascade,
  expires_at timestamptz not null
);

create table if not exists app_meta (
  key   text primary key,
  value text not null
);

-- Shembujt (ID të qëndrueshme). Fjalëkalimet janë SHA-256, si në klasën Perdoruesi.
insert into dentists (id, first_name, last_name, specialization, shift) values
  (1, 'Arben', 'Krasniqi', 'Stomatologji e përgjithshme', 'PARADITE'),
  (2, 'Liridona', 'Berisha', 'Ortodonci', 'PASDITE'),
  (3, 'Besnik', 'Hoxha', 'Endodonci', 'PARADITE'),
  (4, 'Vlora', 'Gashi', 'Kirurgji orale', 'PASDITE')
on conflict (id) do nothing;

insert into services (id, name, duration_min, price_euro, description) values
  (1, 'Kontroll i përgjithshëm', 30, 15.00, 'Kontroll i përgjithshëm i dhëmbëve, kontroll i kariesit dhe këshillim dentar'),
  (2, 'Pastrim i dhëmbëve', 45, 30.00, 'Heqja e gurëzave me ultrazë, pastrim i thellë dhe lustrim'),
  (3, 'Mbushje', 60, 40.00, 'Mbushje estetike kompozite për trajtimin e kariesit'),
  (4, 'Heqje dhëmbi', 45, 35.00, 'Nxjerrje e dhëmbit me anestezi lokale dhe kujdes pas intervenimit'),
  (5, 'Trajtim kanali', 90, 120.00, 'Trajtim i nervit/kanalit të rrënjës dhe mbyllje e plotë'),
  (6, 'Zbardhim', 60, 90.00, 'Zbardhim profesional estetik me xhel dentar')
on conflict (id) do nothing;

insert into patients (id, first_name, last_name, phone, email) values
  (1, 'Besa', 'Hoti', '044 123 456', 'besa.hoti@example.com'),
  (2, 'Driton', 'Morina', '049 765 432', ''),
  (3, 'Elira', 'Shala', '045 222 333', 'elira.shala@example.com'),
  (4, 'Gentrit', 'Rama', '044 999 888', ''),
  (5, 'Medina', 'Kelmendi', '049 111 222', 'medina.k@example.com'),
  (6, 'Edonis', 'Rabushaj', '044 100 200', 'edonis@test.com')
on conflict (id) do nothing;

insert into users (id, full_name, username, password_hash, email, role, patient_id) values
  (1, 'Recepsioni i Klinikës', 'recepsioni', '195f5ffd95d2e0dcaf020ecf0681b12b058e18f9c435e8c696c55657db030723', 'recepsioni@test.com', 'RECEPSIONIST', null),
  (2, 'Edonis Rabushaj', 'edonis', '0d6b5526e07c008e9ef54f67f34446a7df67471a46a8bb7f9b66328d4dbbe9c9', 'edonis@test.com', 'PACIENT', 6)
on conflict (id) do nothing;

insert into app_meta (key, value) values ('samples', '0')
on conflict (key) do nothing;

select setval(pg_get_serial_sequence('dentists', 'id'), greatest((select max(id) from dentists), 1));
select setval(pg_get_serial_sequence('services', 'id'), greatest((select max(id) from services), 1));
select setval(pg_get_serial_sequence('patients', 'id'), greatest((select max(id) from patients), 1));
select setval(pg_get_serial_sequence('users', 'id'), greatest((select max(id) from users), 1));

alter table patients enable row level security;
alter table dentists enable row level security;
alter table services enable row level security;
alter table appointments enable row level security;
alter table users enable row level security;
alter table sessions enable row level security;
alter table app_meta enable row level security;
