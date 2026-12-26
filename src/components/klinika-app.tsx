import { useEffect, useMemo, useState } from "react";
import { CalendarClock, LogOut } from "lucide-react";
import {
  bookAppointment,
  cancelAppointment,
  deleteAppointment,
  getDashboard,
  getSession,
  listFreeSlots,
  loginUser,
  logoutUser,
  moveAppointment,
  registerUser,
  type ApptDTO,
  type DashboardData,
  type PublicUser,
  type ServiceDTO,
} from "@/lib/klinika.functions";
import { euro, formatDateSq } from "@/lib/klinika-rules";

type Banner = { kind: "ok" | "bad"; text: string } | null;

function BannerNote({ banner }: { banner: Banner }) {
  if (!banner) return null;
  return <div className={banner.kind === "ok" ? "banner banner-ok" : "banner banner-bad"}>{banner.text}</div>;
}

export function KlinikaApp() {
  const [user, setUser] = useState<PublicUser | null>(null);
  const [tab, setTab] = useState<"login" | "register">("login");
  const [banner, setBanner] = useState<Banner>(null);
  const [dash, setDash] = useState<DashboardData | null>(null);

  async function refresh() {
    const data = await getDashboard();
    if ("error" in data) {
      setUser(null);
      setDash(null);
      return;
    }
    setUser(data.user);
    setDash(data);
  }

  useEffect(() => {
    getSession()
      .then(async (session) => {
        if (!session.user) return;
        setUser(session.user);
        await refresh();
      })
      .catch(() => setBanner({ kind: "bad", text: "Nuk u hap paneli. Rifreskoni faqen." }));
  }, []);

  if (!user || !dash) {
    return (
      <AuthScreen
        tab={tab}
        setTab={setTab}
        banner={banner}
        onDone={async (next, message) => {
          setBanner({ kind: "ok", text: message });
          if (next) {
            setUser(next);
            await refresh();
          } else {
            setTab("login");
          }
        }}
        onError={(text) => setBanner({ kind: "bad", text })}
      />
    );
  }

  return (
    <Dashboard
      data={dash}
      banner={banner}
      setBanner={setBanner}
      onChange={refresh}
      onLogout={async () => {
        await logoutUser();
        setUser(null);
        setDash(null);
        setBanner(null);
      }}
    />
  );
}

function AuthScreen({
  tab,
  setTab,
  banner,
  onDone,
  onError,
}: {
  tab: "login" | "register";
  setTab: (tab: "login" | "register") => void;
  banner: Banner;
  onDone: (user: PublicUser | null, message: string) => Promise<void>;
  onError: (text: string) => void;
}) {
  const [pending, setPending] = useState(false);

  return (
    <div className="auth-shell">
      <section className="auth-visual">
        <img src="/clinic/hero.png" alt="Recepsioni i klinikës dentare, i ndriçuar dhe i qetë" />
        <div className="scrim" />
        <div className="auth-caption">
          <p className="kicker">AAB · Semestri III</p>
          <h1>Klinika Dentare</h1>
          <p>Termine të qarta, dy ndërrime, pa mbivendosje. E hënë deri të shtunën.</p>
        </div>
      </section>
      <section className="auth-panel">
        <p className="kicker">Caktimi i termineve</p>
        <h2>Hyrje në sistem</h2>
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === "login"} onClick={() => setTab("login")}>
            Kyçu
          </button>
          <button type="button" role="tab" aria-selected={tab === "register"} onClick={() => setTab("register")}>
            Regjistrohu
          </button>
        </div>
        <BannerNote banner={banner} />
        {tab === "login" ? (
          <form
            onSubmit={async (event) => {
              event.preventDefault();
              const form = new FormData(event.currentTarget);
              setPending(true);
              try {
                const result = await loginUser({
                  data: { username: String(form.get("username") ?? ""), password: String(form.get("password") ?? "") },
                });
                if (!result.ok || !result.user) onError(result.message);
                else await onDone(result.user, result.message);
              } finally {
                setPending(false);
              }
            }}
          >
            <label className="field">
              Username ose email
              <input name="username" autoComplete="username" required />
            </label>
            <label className="field">
              Fjalëkalimi
              <input name="password" type="password" autoComplete="current-password" required />
            </label>
            <button className="btn btn-primary" type="submit" disabled={pending}>
              {pending ? "Po kyçet…" : "Kyçu"}
            </button>
          </form>
        ) : (
          <form
            onSubmit={async (event) => {
              event.preventDefault();
              const form = new FormData(event.currentTarget);
              setPending(true);
              try {
                const result = await registerUser({
                  data: {
                    firstName: String(form.get("firstName") ?? ""),
                    lastName: String(form.get("lastName") ?? ""),
                    phone: String(form.get("phone") ?? ""),
                    email: String(form.get("email") ?? ""),
                    username: String(form.get("username") ?? ""),
                    password: String(form.get("password") ?? ""),
                  },
                });
                if (!result.ok) onError(result.message);
                else await onDone(null, result.message);
              } finally {
                setPending(false);
              }
            }}
          >
            <label className="field">
              Emri
              <input name="firstName" required />
            </label>
            <label className="field">
              Mbiemri
              <input name="lastName" required />
            </label>
            <label className="field">
              Telefoni
              <input name="phone" required placeholder="044 123 456" />
            </label>
            <label className="field">
              Email (opsional)
              <input name="email" type="email" />
            </label>
            <label className="field">
              Username
              <input name="username" required minLength={3} autoComplete="username" />
            </label>
            <label className="field">
              Fjalëkalimi
              <input name="password" type="password" required minLength={8} autoComplete="new-password" />
            </label>
            <button className="btn btn-primary" type="submit" disabled={pending}>
              {pending ? "Po ruhet…" : "Krijo llogarinë"}
            </button>
          </form>
        )}
        <details className="demo">
          <summary>Llogari demo për testim</summary>
          <p>Recepsionist: recepsioni / klinika123</p>
          <p>Pacient: edonis / pacienti123</p>
          <p>Mund të përdoret edhe email-i: recepsioni@test.com ose edonis@test.com</p>
        </details>
      </section>
    </div>
  );
}

function Dashboard({
  data,
  banner,
  setBanner,
  onChange,
  onLogout,
}: {
  data: DashboardData;
  banner: Banner;
  setBanner: (banner: Banner) => void;
  onChange: () => Promise<void>;
  onLogout: () => Promise<void>;
}) {
  const isPatient = data.user.role === "PACIENT";
  const active = data.appointments.filter((item) => item.status === "REZERVUAR");
  const cancelled = data.appointments.filter((item) => item.status === "ANULUAR");
  const deleted = data.appointments.filter((item) => item.status === "FSHIRE");
  const total = active.reduce((sum, item) => sum + item.price, 0);
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("");
  const [serviceId, setServiceId] = useState(String(data.services[0]?.id ?? ""));
  const [slots, setSlots] = useState<string[] | null>(null);
  const [slotNote, setSlotNote] = useState("");
  const [bookTime, setBookTime] = useState("");
  const [moveId, setMoveId] = useState<number | null>(null);
  const [pending, setPending] = useState(false);

  const service = data.services.find((item) => String(item.id) === serviceId) ?? data.services[0];

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    return data.appointments.filter((item) => {
      if (item.status === "FSHIRE") return false;
      if (status && item.status !== status) return false;
      if (!q) return true;
      const blob = `${item.code} ${item.patientName} ${item.dentistName} ${item.serviceName} ${item.note}`.toLowerCase();
      return blob.includes(q);
    });
  }, [data.appointments, query, status]);

  const shownTotal = visible.filter((item) => item.active).reduce((sum, item) => sum + item.price, 0);

  async function run(action: () => Promise<{ ok: boolean; message: string }>) {
    setPending(true);
    try {
      const result = await action();
      setBanner({ kind: result.ok ? "ok" : "bad", text: result.message });
      if (result.ok) await onChange();
    } catch {
      setBanner({ kind: "bad", text: "Veprimi dështoi. Provoni përsëri." });
    } finally {
      setPending(false);
    }
  }

  return (
    <>
      <header className="topbar">
        <div className="brand-lock">
          <span className="mark" aria-hidden="true">
            <CalendarClock size={18} />
          </span>
          <div>
            <strong>Klinika Dentare</strong>
            <div className="hours">E hënë–e shtunë · 08:00–20:00</div>
          </div>
        </div>
        <div className="who">
          <span className="role-pill">{isPatient ? "Pacient" : "Recepsionist"}</span>
          <span>{data.user.fullName}</span>
          <button className="btn btn-ghost" type="button" onClick={() => void onLogout()}>
            <LogOut size={16} /> Çkyçu
          </button>
        </div>
      </header>
      <main className="page">
        <section className="hero-band">
          <img src="/clinic/team.png" alt="Ekipi i dentistëve në klinikë" />
          <div className="scrim" />
          <div className="copy">
            <p className="kicker">Paneli</p>
            <h1>Mirë se vini, {data.user.fullName}</h1>
            <p>
              {isPatient
                ? "Rezervoni online, shihni oraret e lira dhe menaxhoni vetëm terminet tuaja."
                : "Rezervime, anulime, riplanifikime dhe çmimorja e klinikës, në një vend."}
            </p>
          </div>
        </section>
        <BannerNote banner={banner} />
        <section className="stats">
          <article className="stat">
            <b>{active.length}</b>
            <span>{isPatient ? "Terminet e mia aktive" : "Terminet aktive"}</span>
          </article>
          <article className="stat">
            <b>{cancelled.length}</b>
            <span>Të anuluara</span>
          </article>
          <article className="stat">
            <b>{deleted.length}</b>
            <span>Të fshira</span>
          </article>
          <article className="stat">
            <b>{data.dentists.length}</b>
            <span>Dentistët</span>
          </article>
          <article className="stat">
            <b>{euro(total)}</b>
            <span>Totali i aktiveve</span>
          </article>
        </section>
        <div className="layout">
          <section className="panel">
            <h2>Rezervo termin</h2>
            <form
              onSubmit={(event) => {
                event.preventDefault();
                const form = new FormData(event.currentTarget);
                void run(() =>
                  bookAppointment({
                    data: {
                      patientId: Number(form.get("patientId")),
                      dentistId: Number(form.get("dentistId")),
                      serviceId: Number(form.get("serviceId")),
                      date: String(form.get("date") ?? ""),
                      time: String(form.get("time") ?? ""),
                      mode: String(form.get("mode") ?? "NE_KLINIKE") === "ONLINE" ? "ONLINE" : "NE_KLINIKE",
                      note: String(form.get("note") ?? ""),
                    },
                  }),
                );
              }}
            >
              {isPatient ? (
                <label className="field">
                  Pacienti
                  <input value={data.user.fullName} disabled />
                </label>
              ) : (
                <label className="field">
                  Pacienti
                  <select name="patientId" required>
                    {data.patients.map((patient) => (
                      <option key={patient.id} value={patient.id}>
                        {patient.code} · {patient.name}
                      </option>
                    ))}
                  </select>
                </label>
              )}
              <label className="field">
                Dentisti
                <select name="dentistId" required>
                  {data.dentists.map((dentist) => (
                    <option key={dentist.id} value={dentist.id}>
                      {dentist.name} — {dentist.shiftLabel}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                Shërbimi
                <select
                  name="serviceId"
                  required
                  value={serviceId}
                  onChange={(event) => setServiceId(event.target.value)}
                >
                  {data.services.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} — {item.priceLabel} ({item.minutes} min)
                    </option>
                  ))}
                </select>
              </label>
              {service ? <ServicePreview service={service} /> : null}
              <label className="field">
                Data
                <input name="date" type="date" required />
              </label>
              <label className="field">
                Ora e fillimit
                <input name="time" type="time" required value={bookTime} onChange={(event) => setBookTime(event.target.value)} />
              </label>
              <label className="field">
                Çfarë duhet rregulluar (opsionale)
                <textarea name="note" maxLength={200} placeholder="p.sh. Dhimbje në dhëmballën e djathtë" />
              </label>
              {!isPatient ? (
                <label className="field">
                  Mënyra e rezervimit
                  <select name="mode">
                    <option value="NE_KLINIKE">Në klinikë</option>
                    <option value="ONLINE">Online</option>
                  </select>
                </label>
              ) : (
                <p className="muted">Rezervimi juaj bëhet online.</p>
              )}
              <button className="btn btn-primary" type="submit" disabled={pending}>
                Rezervo
              </button>
            </form>
          </section>
          <section className="panel" id="oraret">
            <h2>Oraret e lira</h2>
            <form
              onSubmit={(event) => {
                event.preventDefault();
                const form = new FormData(event.currentTarget);
                setPending(true);
                listFreeSlots({
                  data: {
                    dentistId: Number(form.get("dentistId")),
                    serviceId: Number(form.get("serviceId")),
                    date: String(form.get("date") ?? ""),
                  },
                })
                  .then((result) => {
                    if (!result.ok) {
                      setSlots(null);
                      setSlotNote(result.message);
                      return;
                    }
                    setSlots(result.times);
                    setSlotNote(result.times.length ? "Zgjidhni një orë për ta vendosur te rezervimi." : "Nuk ka orë të lira për këtë zgjedhje.");
                  })
                  .catch(() => setSlotNote("Oraret nuk u ngarkuan."))
                  .finally(() => setPending(false));
              }}
            >
              <label className="field">
                Dentisti
                <select name="dentistId" required>
                  {data.dentists.map((dentist) => (
                    <option key={dentist.id} value={dentist.id}>
                      {dentist.name} — {dentist.specialization}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                Shërbimi
                <select name="serviceId" required defaultValue={serviceId}>
                  {data.services.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} ({item.minutes} min)
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                Data
                <input name="date" type="date" required />
              </label>
              <button className="btn btn-primary" type="submit" disabled={pending}>
                Shfaq oraret
              </button>
            </form>
            {slotNote ? <p className="meta">{slotNote}</p> : null}
            {slots && slots.length > 0 ? (
              <div className="chips">
                {slots.map((time) => (
                  <button
                    key={time}
                    type="button"
                    className={bookTime === time ? "chip on" : "chip"}
                    onClick={() => setBookTime(time)}
                  >
                    {time}
                  </button>
                ))}
              </div>
            ) : null}
          </section>
        </div>

        <section className="panel" id="cmimorja">
          <h2>Çmimorja</h2>
          {data.services.map((item) => (
            <article key={item.id} className="price-row">
              <span className="code">{item.code}</span>
              <div>
                <strong>{item.name}</strong>
                <div className="meta">
                  {item.minutes} min · {item.description}
                </div>
              </div>
              <strong>{item.priceLabel}</strong>
            </article>
          ))}
        </section>

        <section className="panel" id="lista">
          <h2>{isPatient ? "Terminet e mia" : "Lista e termineve"}</h2>
          <div className="filters">
            <label className="field">
              Kërko
              <input
                type="search"
                value={query}
                placeholder="TRM-2026-0001 ose Besa"
                onChange={(event) => setQuery(event.target.value)}
              />
            </label>
            <label className="field">
              Statusi
              <select value={status} onChange={(event) => setStatus(event.target.value)}>
                <option value="">Të gjitha</option>
                <option value="REZERVUAR">I rezervuar</option>
                <option value="ANULUAR">I anuluar</option>
                <option value="PERFUNDUAR">I përfunduar</option>
              </select>
            </label>
            <button className="btn btn-ghost" type="button" onClick={() => { setQuery(""); setStatus(""); }}>
              Pastro
            </button>
          </div>
          {visible.length === 0 ? (
            <p className="muted">Asnjë termin nuk përputhet.</p>
          ) : (
            visible.map((item) => (
              <AppointmentRow
                key={item.id}
                item={item}
                pending={pending}
                moving={moveId === item.id}
                onMoveToggle={() => setMoveId(moveId === item.id ? null : item.id)}
                onCancel={() => {
                  if (confirm("A jeni i sigurt që doni ta anuloni këtë termin?")) {
                    void run(() => cancelAppointment({ data: { id: item.id } }));
                  }
                }}
                onDelete={() => {
                  if (confirm("A jeni i sigurt që doni ta fshini këtë termin?")) {
                    void run(() => deleteAppointment({ data: { id: item.id } }));
                  }
                }}
                onSaveMove={(date, time) => void run(() => moveAppointment({ data: { id: item.id, date, time } }))}
              />
            ))
          )}
          <p className="meta">Totali i termineve aktive të shfaqura: {euro(shownTotal)}</p>
        </section>

        <section className="panel" id="fshira">
          <h2>Terminet e fshira</h2>
          {deleted.length === 0 ? (
            <p className="muted">Nuk ka termine të fshira.</p>
          ) : (
            deleted.map((item) => (
              <article key={item.id} className="appt">
                <div className="appt-head">
                  <span className="code">{item.code}</span>
                  <span className="pill pill-FSHIRE">{item.statusLabel}</span>
                </div>
                <p className="meta">
                  {formatDateSq(item.date)} · {item.start}–{item.end} · {item.patientName} · {item.dentistName}
                </p>
                <p className="meta">
                  {item.serviceName} · {item.priceLabel}
                </p>
                {item.note ? <p className="note">Shënim: {item.note}</p> : null}
              </article>
            ))
          )}
        </section>
      </main>
    </>
  );
}

function ServicePreview({ service }: { service: ServiceDTO }) {
  return (
    <div className="preview">
      <strong>{service.priceLabel}</strong>
      <span className="meta"> · {service.minutes} min</span>
      <div>{service.description}</div>
    </div>
  );
}

function AppointmentRow({
  item,
  pending,
  moving,
  onMoveToggle,
  onCancel,
  onDelete,
  onSaveMove,
}: {
  item: ApptDTO;
  pending: boolean;
  moving: boolean;
  onMoveToggle: () => void;
  onCancel: () => void;
  onDelete: () => void;
  onSaveMove: (date: string, time: string) => void;
}) {
  return (
    <article className="appt">
      <div className="appt-head">
        <span className="code">{item.code}</span>
        <span className={`pill pill-${item.status}`}>{item.statusLabel}</span>
      </div>
      <p className="meta">
        {formatDateSq(item.date)} · {item.start}–{item.end}
      </p>
      <p>
        {item.patientName} <span className="meta">{item.patientCode}</span>
      </p>
      <p className="meta">
        {item.dentistName} · {item.serviceName} · {item.priceLabel} · {item.modeLabel}
      </p>
      {item.note ? <p className="note">Shënim: {item.note}</p> : null}
      <div className="actions">
        {item.active ? (
          <>
            <button className="btn btn-ghost" type="button" disabled={pending} onClick={onCancel}>
              Anulo
            </button>
            <button className="btn btn-ghost" type="button" disabled={pending} onClick={onMoveToggle}>
              Riplanifiko
            </button>
          </>
        ) : null}
        <button className="btn btn-danger" type="button" disabled={pending} onClick={onDelete}>
          Fshi
        </button>
      </div>
      {moving && item.active ? (
        <form
          className="move"
          onSubmit={(event) => {
            event.preventDefault();
            const form = new FormData(event.currentTarget);
            onSaveMove(String(form.get("date") ?? ""), String(form.get("time") ?? ""));
          }}
        >
          <input name="date" type="date" required aria-label="Data e re" />
          <input name="time" type="time" required aria-label="Ora e re" />
          <button className="btn btn-primary" type="submit" disabled={pending}>
            Ruaj
          </button>
        </form>
      ) : null}
    </article>
  );
}
