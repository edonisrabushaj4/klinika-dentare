/** Rregullat e biznesit të klinikës, të njëjta me MenaxheriTermineve (pa databazë). */

export type Shift = "PARADITE" | "PASDITE";
export type ApptStatus = "REZERVUAR" | "ANULUAR" | "PERFUNDUAR" | "FSHIRE";
export type BookMode = "NE_KLINIKE" | "ONLINE";

export const SHIFTS: Record<Shift, { start: number; end: number; label: string }> = {
  PARADITE: { start: 8 * 60, end: 14 * 60, label: "Paradite (08:00-14:00)" },
  PASDITE: { start: 14 * 60, end: 20 * 60, label: "Pasdite (14:00-20:00)" },
};

export type BusySlot = {
  id: number;
  patientId: number;
  dentistId: number;
  date: string;
  startMin: number;
  endMin: number;
  status: ApptStatus;
};

export function padTime(totalMin: number): string {
  const m = Math.round(totalMin);
  const h = Math.floor(m / 60);
  const min = m % 60;
  return `${String(h).padStart(2, "0")}:${String(min).padStart(2, "0")}`;
}

export function parseTime(value: string): number | null {
  const m = /^(\d{2}):(\d{2})$/.exec(value.trim());
  if (!m) return null;
  const h = Number(m[1]);
  const min = Number(m[2]);
  if (h > 23 || min > 59) return null;
  return h * 60 + min;
}

export function isRealDate(iso: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) return false;
  const [y, mo, d] = iso.split("-").map(Number);
  const dt = new Date(Date.UTC(y, mo - 1, d));
  return dt.getUTCFullYear() === y && dt.getUTCMonth() === mo - 1 && dt.getUTCDate() === d;
}

export function isSunday(iso: string): boolean {
  const [y, mo, d] = iso.split("-").map(Number);
  return new Date(Date.UTC(y, mo - 1, d)).getUTCDay() === 0;
}

export function formatDateSq(iso: string): string {
  const [y, mo, d] = iso.split("-");
  return `${d}.${mo}.${y}`;
}

export function belgradeNow(now = new Date()): { date: string; minutes: number } {
  const fmt = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Europe/Belgrade",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hourCycle: "h23",
  });
  const parts = Object.fromEntries(fmt.formatToParts(now).map((p) => [p.type, p.value]));
  return {
    date: `${parts.year}-${parts.month}-${parts.day}`,
    minutes: Number(parts.hour) * 60 + Number(parts.minute) + Number(parts.second) / 60,
  };
}

export function nextWorkDay(iso: string): string {
  const [y, mo, d] = iso.split("-").map(Number);
  const dt = new Date(Date.UTC(y, mo - 1, d));
  while (dt.getUTCDay() === 0) dt.setUTCDate(dt.getUTCDate() + 1);
  const yy = dt.getUTCFullYear();
  const mm = String(dt.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(dt.getUTCDate()).padStart(2, "0");
  return `${yy}-${mm}-${dd}`;
}

export function addDays(iso: string, days: number): string {
  const [y, mo, d] = iso.split("-").map(Number);
  const dt = new Date(Date.UTC(y, mo - 1, d + days));
  const yy = dt.getUTCFullYear();
  const mm = String(dt.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(dt.getUTCDate()).padStart(2, "0");
  return `${yy}-${mm}-${dd}`;
}

export type BookingInput = {
  patient: { id: number; name: string } | null;
  dentist: { id: number; name: string; shift: Shift } | null;
  service: { minutes: number } | null;
  date: string | null;
  startMin: number | null;
  mode: BookMode | null;
  today: string;
  nowMin: number;
  existing: BusySlot[];
  excludeId?: number;
};

/** Kthen mesazhin e refuzimit, ose null nëse rezervimi lejohet. */
export function validateBooking(input: BookingInput): string | null {
  const { patient, dentist, service, date, startMin, mode, today, nowMin, existing, excludeId } = input;
  if (!patient) return "Pacienti është i detyrueshëm.";
  if (!dentist) return "Dentisti është i detyrueshëm.";
  if (!service) return "Shërbimi është i detyrueshëm.";
  if (!date) return "Data është e detyrueshme.";
  if (startMin == null) return "Ora e fillimit është e detyrueshme.";
  if (!mode) return "Mënyra e rezervimit është e detyrueshme.";
  if (!isRealDate(date)) return "Data nuk është e vlefshme.";

  if (date < today) {
    return `Nuk lejohet rezervim në datë të kaluar (${formatDateSq(date)}).`;
  }
  if (date === today && startMin < nowMin) {
    return `Nuk lejohet rezervim në orë që ka kaluar (${padTime(startMin)}).`;
  }
  if (isSunday(date)) {
    return `Klinika është e mbyllur të dielën (${formatDateSq(date)}).`;
  }

  const endMin = startMin + service.minutes;
  const shift = SHIFTS[dentist.shift];
  const wraps = endMin >= 24 * 60 || endMin < startMin;
  if (wraps || startMin < shift.start || endMin > shift.end) {
    return (
      `${dentist.name} punon në ndërrimin ${shift.label}. Termini ${padTime(startMin)}-${padTime(endMin)}` +
      ` (${service.minutes} min) nuk është brenda këtij ndërrimi.`
    );
  }

  for (const slot of existing) {
    if (slot.id === excludeId) continue;
    if (slot.status !== "REZERVUAR") continue;
    if (slot.date !== date) continue;
    const overlaps = startMin < slot.endMin && slot.startMin < endMin;
    if (!overlaps) continue;
    const span = `${padTime(slot.startMin)}-${padTime(slot.endMin)}`;
    if (slot.dentistId === dentist.id) {
      return `${dentist.name} ka tashmë termin tjetër në këtë orar (${span}).`;
    }
    if (slot.patientId === patient.id) {
      return `Pacienti ${patient.name} ka tashmë termin tjetër në këtë orar (${span}).`;
    }
  }
  return null;
}

/** Orët e lira çdo 15 minuta, vetëm për dentistin (pacient prove pa termine). */
export function freeStartTimes(input: {
  dentist: { id: number; name: string; shift: Shift };
  service: { minutes: number };
  date: string;
  today: string;
  nowMin: number;
  existing: BusySlot[];
}): number[] {
  const shift = SHIFTS[input.dentist.shift];
  const out: number[] = [];
  for (let t = shift.start; t < shift.end; t += 15) {
    const err = validateBooking({
      patient: { id: 0, name: "Prove Prove" },
      dentist: input.dentist,
      service: input.service,
      date: input.date,
      startMin: t,
      mode: "NE_KLINIKE",
      today: input.today,
      nowMin: input.nowMin,
      existing: input.existing,
    });
    if (err == null) out.push(t);
  }
  return out;
}

export function phoneError(phone: string): string | null {
  const trimmed = phone.trim();
  if (!trimmed) return "Numri i telefonit të pacientit është i detyrueshëm.";
  const digits = trimmed.replace(/[^0-9]/g, "");
  if (!/^[0-9+\- ]+$/.test(trimmed) || digits.length < 8) {
    return "Numri i telefonit nuk është valid (duhen të paktën 8 shifra).";
  }
  return null;
}

export function euro(amount: number): string {
  return `${amount.toFixed(2)} €`;
}
