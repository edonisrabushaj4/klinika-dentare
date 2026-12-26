# Klinika Dentare

Caktimi i termineve për një klinikë dentare: dy ndërrime (08:00–14:00 dhe 14:00–20:00), e hënë–e shtunë, pa mbivendosje, me çmime, kode unike dhe role (recepsionist / pacient).

- Versioni web (ky projekt) ruan të dhënat në Postgres. Skema: [`migrations/0002_klinika.sql`](migrations/0002_klinika.sql).
- Versioni origjinal në Java (konsolë + server) është te [`java/`](java/).

## Llogari demo

| Roli | Username | Fjalëkalimi |
| --- | --- | --- |
| Recepsionist | recepsioni | klinika123 |
| Pacient | edonis | pacienti123 |

Kyçja pranon edhe email-in (`recepsioni@test.com`, `edonis@test.com`).
