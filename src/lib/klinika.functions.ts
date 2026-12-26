import { createServerFn } from "@tanstack/react-start";
import { getSql, type Sql } from "@/lib/db";
import {
  addDays,
  belgradeNow,
  euro,
  freeStartTimes,
  nextWorkDay,
  padTime,
  parseTime,
  phoneError,
  validateBooking,
  type ApptStatus,
  type BookMode,
  type BusySlot,
  type Shift,
} from "@/lib/klinika-rules";

const COOKIE = "KLINIKA_SESSION";

export type PublicUser = {
  id: number;
  fullName: string;
  username: string;
  email: string;
  role: "RECEPSIONIST" | "PACIENT";
  patientId: number | null;
};

export type DentistDTO = {
  id: number;
  code: string;
  name: string;
  specialization: string;
  shift: Shift;
  shiftLabel: string;
};

export type ServiceDTO = {
  id: number;
  code: string;
  name: string;
  minutes: number;
  price: number;
  priceLabel: string;
  description: string;
};

export type PatientDTO = {
  id: number;
  code: string;
  name: string;
  phone: string;
  email: string;
};

export type ApptDTO = {
  id: number;
  code: string;
  date: string;
  start: string;
  end: string;
  patientId: number;
  patientName: string;
  patientCode: string;
  dentistId: number;
  dentistName: string;
  dentistCode: string;
  serviceName: string;
  priceLabel: string;
  price: number;
  mode: BookMode;
  modeLabel: string;
  status: ApptStatus;
  statusLabel: string;
  note: string;
  active: boolean;
};

type ActionResult = { ok: true; message: string } | { ok: false; message: string };

async function sha256(text: string): Promise<string> {
  const { createHash } = await import("node:crypto");
  return createHash("sha256").update(text, "utf8").digest("hex");
}

async function randomToken(): Promise<string> {
  const { randomBytes } = await import("node:crypto");
  return randomBytes(32).toString("hex");
}

function codeOf(prefix: string, id: number, width = 3): string {
  return `${prefix}-${String(id).padStart(width, "0")}`;
}

const STATUS_LABEL: Record<ApptStatus, string> = {
  REZERVUAR: "I rezervuar",
  ANULUAR: "I anuluar",
  PERFUNDUAR: "I përfunduar",
  FSHIRE: "I fshirë",
};

const MODE_LABEL: Record<BookMode, string> = {
  NE_KLINIKE: "Në klinikë",
  ONLINE: "Online",
};

function shiftLabel(shift: Shift): string {
  return shift === "PARADITE" ? "Paradite (08:00-14:00)" : "Pasdite (14:00-20:00)";
}

type UserRow = {
  id: number;
  full_name: string;
  username: string;
  email: string;
  role: "RECEPSIONIST" | "PACIENT";
  patient_id: number | null;
};

function toUser(row: UserRow): PublicUser {
  return {
    id: row.id,
    fullName: row.full_name,
    username: row.username,
    email: row.email,
    role: row.role,
    patientId: row.patient_id,
  };
}

async function readCookie(): Promise<string | undefined> {
  const { getCookie } = await import("@tanstack/react-start/server");
  return getCookie(COOKIE);
}

async function writeCookie(token: string, maxAge: number) {
  const { setCookie, getRequest } = await import("@tanstack/react-start/server");
  let secure = false;
  try {
    const req = getRequest();
    const forwarded = req.headers.get("x-forwarded-proto");
    secure = forwarded
      ? forwarded.split(",")[0].trim() === "https"
      : new URL(req.url).protocol === "https:";
  } catch {
    secure = false;
  }
  setCookie(COOKIE, token, {
    path: "/",
    httpOnly: true,
    sameSite: "lax",
    secure,
    maxAge,
  });
}

async function currentUser(sql: Sql): Promise<PublicUser | null> {
  const token = await readCookie();
  if (!token) return null;
  const rows = await sql<UserRow>`
    select u.id, u.full_name, u.username, u.email, u.role, u.patient_id
    from sessions s
    join users u on u.id = s.user_id
    where s.token = ${token} and s.expires_at > now()
  `;
  return rows[0] ? toUser(rows[0]) : null;
}

async function requireUser(sql: Sql): Promise<PublicUser | { ok: false; message: string }> {
  const user = await currentUser(sql);
  if (!user) return { ok: false, message: "Duhet të kyçeni." };
  return user;
}

function isUser(value: PublicUser | ActionResult): value is PublicUser {
  return "role" in value;
}

type DentistRow = {
  id: number;
  first_name: string;
  last_name: string;
  specialization: string;
  shift: Shift;
};

function mapDentist(d: DentistRow): DentistDTO {
  return {
    id: d.id,
    code: codeOf("DNT", d.id),
    name: `Dr. ${d.first_name} ${d.last_name}`,
    specialization: d.specialization,
    shift: d.shift,
    shiftLabel: shiftLabel(d.shift),
  };
}

type ServiceRow = {
  id: number;
  name: string;
  duration_min: number;
  price_euro: string;
  description: string;
};

function mapService(s: ServiceRow): ServiceDTO {
  const price = Number(s.price_euro);
  return {
    id: s.id,
    code: codeOf("SHB", s.id),
    name: s.name,
    minutes: s.duration_min,
    price,
    priceLabel: euro(price),
    description: s.description,
  };
}

async function loadDentists(sql: Sql): Promise<DentistDTO[]> {
  const rows = await sql<DentistRow>`select id, first_name, last_name, specialization, shift from dentists order by id`;
  return rows.map(mapDentist);
}

async function loadServices(sql: Sql): Promise<ServiceDTO[]> {
  const rows = await sql<ServiceRow>`select id, name, duration_min, price_euro, description from services order by id`;
  return rows.map(mapService);
}

async function loadPatients(sql: Sql): Promise<PatientDTO[]> {
  const rows = await sql<{ id: number; first_name: string; last_name: string; phone: string; email: string }>`
    select id, first_name, last_name, phone, email from patients order by id
  `;
  return rows.map((p) => ({
    id: p.id,
    code: codeOf("PAC", p.id),
    name: `${p.first_name} ${p.last_name}`,
    phone: p.phone,
    email: p.email,
  }));
}

type ApptRow = {
  id: number;
  code: string;
  appt_date: string;
  start_time: string;
  mode: BookMode;
  status: ApptStatus;
  note: string;
  patient_id: number;
  patient_first: string;
  patient_last: string;
  dentist_id: number;
  dentist_first: string;
  dentist_last: string;
  service_name: string;
  duration_min: number;
  price_euro: string;
};

function mapAppt(row: ApptRow): ApptDTO {
  const startMin = parseTime(row.start_time.slice(0, 5)) ?? 0;
  const price = Number(row.price_euro);
  return {
    id: row.id,
    code: row.code,
    date: row.appt_date,
    start: padTime(startMin),
    end: padTime(startMin + row.duration_min),
    patientId: row.patient_id,
    patientName: `${row.patient_first} ${row.patient_last}`,
    patientCode: codeOf("PAC", row.patient_id),
    dentistId: row.dentist_id,
    dentistName: `Dr. ${row.dentist_first} ${row.dentist_last}`,
    dentistCode: codeOf("DNT", row.dentist_id),
    serviceName: row.service_name,
    price,
    priceLabel: euro(price),
    mode: row.mode,
    modeLabel: MODE_LABEL[row.mode],
    status: row.status,
    statusLabel: STATUS_LABEL[row.status],
    note: row.note,
    active: row.status === "REZERVUAR",
  };
}

const APPT_SELECT = `
  select a.id, a.code, a.appt_date::text as appt_date, a.start_time, a.mode, a.status, a.note,
         p.id as patient_id, p.first_name as patient_first, p.last_name as patient_last,
         d.id as dentist_id, d.first_name as dentist_first, d.last_name as dentist_last,
         s.name as service_name, s.duration_min, s.price_euro
  from appointments a
  join patients p on p.id = a.patient_id
  join dentists d on d.id = a.dentist_id
  join services s on s.id = a.service_id
`;

async function loadAppointments(sql: Sql, patientId: number | null): Promise<ApptDTO[]> {
  const rows =
    patientId == null
      ? await sql.query<ApptRow>(`${APPT_SELECT} order by a.appt_date, a.start_time, a.id`)
      : await sql.query<ApptRow>(`${APPT_SELECT} where a.patient_id = $1 order by a.appt_date, a.start_time, a.id`, [
          patientId,
        ]);
  return rows.map(mapAppt);
}

async function busyOn(sql: Sql, date: string): Promise<BusySlot[]> {
  const rows = await sql<{
    id: number;
    patient_id: number;
    dentist_id: number;
    appt_date: string;
    start_time: string;
    status: ApptStatus;
    duration_min: number;
  }>`
    select a.id, a.patient_id, a.dentist_id, a.appt_date::text as appt_date, a.start_time, a.status, s.duration_min
    from appointments a
    join services s on s.id = a.service_id
    where a.appt_date = ${date} and a.status = 'REZERVUAR'
  `;
  return rows.map((r) => {
    const startMin = parseTime(r.start_time.slice(0, 5)) ?? 0;
    return {
      id: r.id,
      patientId: r.patient_id,
      dentistId: r.dentist_id,
      date: r.appt_date,
      startMin,
      endMin: startMin + r.duration_min,
      status: r.status,
    };
  });
}

async function seedSamples(sql: Sql) {
  const claimed = await sql<{ key: string }>`
    update app_meta set value = '1' where key = 'samples' and value = '0' returning key
  `;
  if (!claimed.length) return;
  const today = belgradeNow().date;
  const day1 = nextWorkDay(addDays(today, 1));
  const day2 = nextWorkDay(addDays(day1, 1));
  const samples: Array<[number, number, number, string, string, BookMode, string]> = [
    [1, 1, 1, day1, "09:00", "NE_KLINIKE", "Kontroll rutinë"],
    [2, 2, 2, day1, "15:00", "ONLINE", "Gurëza dhe ngjyrosje nga kafeja"],
    [3, 3, 5, day2, "10:30", "ONLINE", "Dhimbje në dhëmballën e djathtë"],
  ];
  for (const [patientId, dentistId, serviceId, date, time, mode, note] of samples) {
    await insertAppointment(sql, { patientId, dentistId, serviceId, date, time, mode, note });
  }
}

async function insertAppointment(
  sql: Sql,
  input: {
    patientId: number;
    dentistId: number;
    serviceId: number;
    date: string;
    time: string;
    mode: BookMode;
    note: string;
  },
): Promise<number> {
  const year = belgradeNow().date.slice(0, 4);
  const pending = `TMP-${await randomToken()}`;
  const rows = await sql<{ id: number }>`
    insert into appointments (patient_id, dentist_id, service_id, appt_date, start_time, mode, status, note, code)
    values (${input.patientId}, ${input.dentistId}, ${input.serviceId}, ${input.date}, ${input.time}, ${input.mode}, 'REZERVUAR', ${input.note}, ${pending})
    returning id
  `;
  const id = rows[0].id;
  const code = `TRM-${year}-${String(id).padStart(4, "0")}`;
  await sql`update appointments set code = ${code} where id = ${id}`;
  return id;
}

async function bookChecked(
  sql: Sql,
  input: {
    patientId: number;
    dentistId: number;
    serviceId: number;
    date: string;
    time: string;
    mode: BookMode;
    note: string;
    excludeId?: number;
  },
): Promise<ActionResult> {
  const dentists = await loadDentists(sql);
  const services = await loadServices(sql);
  const patients = await loadPatients(sql);
  const dentist = dentists.find((d) => d.id === input.dentistId) ?? null;
  const service = services.find((s) => s.id === input.serviceId) ?? null;
  const patient = patients.find((p) => p.id === input.patientId) ?? null;
  const now = belgradeNow();
  const existing = input.date ? await busyOn(sql, input.date) : [];
  const error = validateBooking({
    patient: patient ? { id: patient.id, name: patient.name } : null,
    dentist: dentist ? { id: dentist.id, name: dentist.name, shift: dentist.shift } : null,
    service: service ? { minutes: service.minutes } : null,
    date: input.date,
    startMin: parseTime(input.time),
    mode: input.mode,
    today: now.date,
    nowMin: now.minutes,
    existing,
    excludeId: input.excludeId,
  });
  if (error) return { ok: false, message: error };
  if (input.excludeId != null) {
    await sql`
      update appointments
      set appt_date = ${input.date}, start_time = ${input.time}
      where id = ${input.excludeId} and status = 'REZERVUAR'
    `;
    return { ok: true, message: "Termini u zhvendos me sukses." };
  }
  const id = await insertAppointment(sql, input);
  const code = `TRM-${now.date.slice(0, 4)}-${String(id).padStart(4, "0")}`;
  return { ok: true, message: `Termini u rezervua me sukses: ${code}` };
}

function owns(user: PublicUser, patientId: number): boolean {
  return user.role === "RECEPSIONIST" || user.patientId === patientId;
}

export const getSession = createServerFn({ method: "GET" }).handler(async () => {
  const sql = await getSql();
  await seedSamples(sql);
  const user = await currentUser(sql);
  return { user };
});

export const loginUser = createServerFn({ method: "POST" })
  .validator((data: { username: string; password: string }) => ({
    username: (data.username ?? "").trim(),
    password: data.password ?? "",
  }))
  .handler(async ({ data }): Promise<ActionResult & { user?: PublicUser }> => {
    if (!data.username || !data.password) {
      return { ok: false, message: "Username dhe fjalëkalimi janë të detyrueshëm." };
    }
    const sql = await getSql();
    const rows = await sql<UserRow & { password_hash: string }>`
      select id, full_name, username, email, role, patient_id, password_hash
      from users
      where lower(username) = lower(${data.username})
         or (email <> '' and lower(email) = lower(${data.username}))
      limit 1
    `;
    const row = rows[0];
    const hash = await sha256(data.password);
    if (!row || row.password_hash !== hash) {
      return { ok: false, message: "Username ose fjalëkalim i pasaktë." };
    }
    const token = await randomToken();
    await sql`insert into sessions (token, user_id, expires_at) values (${token}, ${row.id}, now() + interval '14 days')`;
    await writeCookie(token, 60 * 60 * 24 * 14);
    const user = toUser(row);
    return { ok: true, message: `Mirësevini, ${user.fullName}.`, user };
  });

export const logoutUser = createServerFn({ method: "POST" }).handler(async () => {
  const sql = await getSql();
  const token = await readCookie();
  if (token) await sql`delete from sessions where token = ${token}`;
  await writeCookie("", 0);
  return { ok: true as const };
});

export const registerUser = createServerFn({ method: "POST" })
  .validator(
    (data: {
      firstName: string;
      lastName: string;
      phone: string;
      email: string;
      username: string;
      password: string;
    }) => ({
      firstName: (data.firstName ?? "").trim(),
      lastName: (data.lastName ?? "").trim(),
      phone: (data.phone ?? "").trim(),
      email: (data.email ?? "").trim(),
      username: (data.username ?? "").trim(),
      password: data.password ?? "",
    }),
  )
  .handler(async ({ data }): Promise<ActionResult> => {
    if (!data.firstName) return { ok: false, message: "Emri i pacientit është i detyrueshëm." };
    if (!data.lastName) return { ok: false, message: "Mbiemri i pacientit është i detyrueshëm." };
    const phone = phoneError(data.phone);
    if (phone) return { ok: false, message: phone };
    if (data.email && !data.email.includes("@")) return { ok: false, message: "Email-i nuk është valid." };
    if (!data.username) return { ok: false, message: "Username është i detyrueshëm." };
    if (data.username.length < 3 || data.username.includes(" ")) {
      return { ok: false, message: "Username duhet të ketë të paktën 3 karaktere dhe pa hapësira." };
    }
    if (!data.password) return { ok: false, message: "Fjalëkalimi është i detyrueshëm." };
    if (data.password.length < 8) {
      return { ok: false, message: "Fjalëkalimi duhet të ketë të paktën 8 karaktere." };
    }
    const sql = await getSql();
    const takenUser = await sql<{ id: number }>`select id from users where lower(username) = lower(${data.username}) limit 1`;
    if (takenUser.length) return { ok: false, message: `Username "${data.username}" është i zënë. Zgjidhni një tjetër.` };
    if (data.email) {
      const takenMail = await sql<{ id: number }>`select id from users where lower(email) = lower(${data.email}) limit 1`;
      if (takenMail.length) return { ok: false, message: `Email-i "${data.email}" është i zënë. Përdorni një tjetër.` };
    }
    const hash = await sha256(data.password);
    const fullName = `${data.firstName} ${data.lastName}`;
    try {
      await sql`
        with p as (
          insert into patients (first_name, last_name, phone, email)
          values (${data.firstName}, ${data.lastName}, ${data.phone}, ${data.email})
          returning id
        )
        insert into users (full_name, username, password_hash, email, role, patient_id)
        select ${fullName}, ${data.username}, ${hash}, ${data.email}, 'PACIENT', id from p
      `;
    } catch {
      return { ok: false, message: "Regjistrimi dështoi. Kontrolloni të dhënat dhe provoni përsëri." };
    }
    return { ok: true, message: `Regjistrimi u krye me sukses. Tani mund të kyçeni si "${data.username}".` };
  });

export type DashboardData = {
  user: PublicUser;
  dentists: DentistDTO[];
  services: ServiceDTO[];
  patients: PatientDTO[];
  appointments: ApptDTO[];
};

export const getDashboard = createServerFn({ method: "GET" }).handler(async (): Promise<DashboardData | { error: string }> => {
  const sql = await getSql();
  await seedSamples(sql);
  const user = await currentUser(sql);
  if (!user) return { error: "Duhet të kyçeni." };
  const scope = user.role === "PACIENT" ? user.patientId : null;
  const [dentists, services, patients, appointments] = await Promise.all([
    loadDentists(sql),
    loadServices(sql),
    user.role === "RECEPSIONIST" ? loadPatients(sql) : Promise.resolve([] as PatientDTO[]),
    loadAppointments(sql, scope),
  ]);
  return { user, dentists, services, patients, appointments };
});

export const listFreeSlots = createServerFn({ method: "POST" })
  .validator((data: { dentistId: number; serviceId: number; date: string }) => data)
  .handler(async ({ data }): Promise<{ ok: true; times: string[] } | { ok: false; message: string }> => {
    const sql = await getSql();
    const user = await requireUser(sql);
    if (!isUser(user)) return user;
    const dentists = await loadDentists(sql);
    const services = await loadServices(sql);
    const dentist = dentists.find((d) => d.id === Number(data.dentistId));
    const service = services.find((s) => s.id === Number(data.serviceId));
    if (!dentist || !service || !data.date) {
      return { ok: false, message: "Zgjidhni dentistin, shërbimin dhe një datë të vlefshme." };
    }
    const now = belgradeNow();
    const existing = await busyOn(sql, data.date);
    const times = freeStartTimes({
      dentist: { id: dentist.id, name: dentist.name, shift: dentist.shift },
      service: { minutes: service.minutes },
      date: data.date,
      today: now.date,
      nowMin: now.minutes,
      existing,
    });
    return { ok: true, times: times.map(padTime) };
  });

export const bookAppointment = createServerFn({ method: "POST" })
  .validator(
    (data: {
      patientId?: number;
      dentistId: number;
      serviceId: number;
      date: string;
      time: string;
      mode?: BookMode;
      note?: string;
    }) => data,
  )
  .handler(async ({ data }): Promise<ActionResult> => {
    const sql = await getSql();
    const user = await requireUser(sql);
    if (!isUser(user)) return user;
    const note = (data.note ?? "").trim().slice(0, 200);
    const time = (data.time ?? "").slice(0, 5);
    if (user.role === "PACIENT") {
      if (user.patientId == null) return { ok: false, message: "Llogaria nuk është e lidhur me një pacient." };
      return bookChecked(sql, {
        patientId: user.patientId,
        dentistId: Number(data.dentistId),
        serviceId: Number(data.serviceId),
        date: data.date,
        time,
        mode: "ONLINE",
        note,
      });
    }
    return bookChecked(sql, {
      patientId: Number(data.patientId),
      dentistId: Number(data.dentistId),
      serviceId: Number(data.serviceId),
      date: data.date,
      time,
      mode: data.mode === "ONLINE" ? "ONLINE" : "NE_KLINIKE",
      note,
    });
  });

async function appointmentFor(sql: Sql, id: number) {
  const rows = await sql<{ id: number; patient_id: number; status: ApptStatus }>`
    select id, patient_id, status from appointments where id = ${id}
  `;
  return rows[0] ?? null;
}

export const cancelAppointment = createServerFn({ method: "POST" })
  .validator((data: { id: number }) => data)
  .handler(async ({ data }): Promise<ActionResult> => {
    const sql = await getSql();
    const user = await requireUser(sql);
    if (!isUser(user)) return user;
    const row = await appointmentFor(sql, Number(data.id));
    if (!row) return { ok: false, message: `Termini #${data.id} nuk ekziston.` };
    if (!owns(user, row.patient_id)) return { ok: false, message: "Mund të ndryshoni vetëm terminet tuaja." };
    if (row.status === "ANULUAR") return { ok: false, message: `Termini #${data.id} është tashmë i anuluar.` };
    if (row.status === "PERFUNDUAR") {
      return { ok: false, message: `Termini #${data.id} është përfunduar dhe nuk mund të anulohet.` };
    }
    if (row.status === "FSHIRE") return { ok: false, message: `Termini #${data.id} nuk ekziston.` };
    await sql`update appointments set status = 'ANULUAR' where id = ${row.id}`;
    return { ok: true, message: `Termini #${row.id} u anulua. Orari u lirua.` };
  });

export const deleteAppointment = createServerFn({ method: "POST" })
  .validator((data: { id: number }) => data)
  .handler(async ({ data }): Promise<ActionResult> => {
    const sql = await getSql();
    const user = await requireUser(sql);
    if (!isUser(user)) return user;
    const row = await appointmentFor(sql, Number(data.id));
    if (!row || row.status === "FSHIRE") return { ok: false, message: `Termini #${data.id} nuk ekziston.` };
    if (!owns(user, row.patient_id)) return { ok: false, message: "Mund të ndryshoni vetëm terminet tuaja." };
    await sql`update appointments set status = 'FSHIRE' where id = ${row.id}`;
    return { ok: true, message: `Termini #${row.id} u fshi me sukses.` };
  });

export const moveAppointment = createServerFn({ method: "POST" })
  .validator((data: { id: number; date: string; time: string }) => data)
  .handler(async ({ data }): Promise<ActionResult> => {
    const sql = await getSql();
    const user = await requireUser(sql);
    if (!isUser(user)) return user;
    const rows = await sql<{
      id: number;
      patient_id: number;
      dentist_id: number;
      service_id: number;
      mode: BookMode;
      status: ApptStatus;
      note: string;
    }>`
      select id, patient_id, dentist_id, service_id, mode, status, note
      from appointments where id = ${Number(data.id)}
    `;
    const row = rows[0];
    if (!row) return { ok: false, message: `Termini #${data.id} nuk ekziston.` };
    if (!owns(user, row.patient_id)) return { ok: false, message: "Mund të ndryshoni vetëm terminet tuaja." };
    if (row.status !== "REZERVUAR") {
      const label = STATUS_LABEL[row.status].toLowerCase();
      return { ok: false, message: `Termini #${row.id} është ${label} dhe nuk mund të zhvendoset.` };
    }
    const result = await bookChecked(sql, {
      patientId: row.patient_id,
      dentistId: row.dentist_id,
      serviceId: row.service_id,
      date: data.date,
      time: (data.time ?? "").slice(0, 5),
      mode: row.mode,
      note: row.note,
      excludeId: row.id,
    });
    if (!result.ok) return { ok: false, message: `Zhvendosja u refuzua: ${result.message}` };
    return result;
  });
