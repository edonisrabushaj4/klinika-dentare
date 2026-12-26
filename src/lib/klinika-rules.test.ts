import assert from "node:assert/strict";
import test from "node:test";
import {
  addDays,
  belgradeNow,
  freeStartTimes,
  isSunday,
  nextWorkDay,
  parseTime,
  validateBooking,
  type BookingInput,
  type BusySlot,
} from "./klinika-rules.ts";

const monday = nextWorkDay(addDays(belgradeNow().date, 1));
let cursor = monday;
while (isSunday(cursor)) cursor = addDays(cursor, 1);
const work = cursor;
const sunday = (() => {
  let d = work;
  while (!isSunday(d)) d = addDays(d, 1);
  return d;
})();

const arben = { id: 1, name: "Dr. Arben Krasniqi", shift: "PARADITE" as const };
const liridona = { id: 2, name: "Dr. Liridona Berisha", shift: "PASDITE" as const };
const besnik = { id: 3, name: "Dr. Besnik Hoxha", shift: "PARADITE" as const };
const kontroll = { minutes: 30 };
const pastrim = { minutes: 45 };
const besa = { id: 1, name: "Besa Hoti" };
const driton = { id: 2, name: "Driton Morina" };

function book(partial: Partial<BookingInput> & Pick<BookingInput, "patient" | "dentist" | "service" | "startMin">): string | null {
  return validateBooking({
    date: work,
    mode: "NE_KLINIKE",
    today: "2000-01-01",
    nowMin: 0,
    existing: [],
    ...partial,
  });
}

test("rezervim normal 09:00 + 30 min", () => {
  assert.equal(book({ patient: besa, dentist: arben, service: kontroll, startMin: parseTime("09:00") }), null);
});

test("mbivendosje dentisti dhe pacienti, kufiri 09:45 lejohet", () => {
  const existing: BusySlot[] = [
    { id: 1, patientId: 1, dentistId: 1, date: work, startMin: 9 * 60, endMin: 9 * 60 + 45, status: "REZERVUAR" },
  ];
  assert.match(
    book({ patient: driton, dentist: arben, service: kontroll, startMin: parseTime("09:15"), existing }) ?? "",
    /ka tashmë termin tjetër/,
  );
  assert.match(
    book({ patient: besa, dentist: besnik, service: kontroll, startMin: parseTime("09:30"), existing }) ?? "",
    /Pacienti Besa Hoti ka tashmë termin/,
  );
  assert.equal(
    book({ patient: driton, dentist: arben, service: kontroll, startMin: parseTime("09:45"), existing }),
    null,
  );
});

test("fundi i ndërrimit", () => {
  assert.equal(book({ patient: besa, dentist: arben, service: kontroll, startMin: parseTime("13:30") }), null);
  assert.match(
    book({ patient: driton, dentist: arben, service: kontroll, startMin: parseTime("13:45") }) ?? "",
    /nuk është brenda këtij ndërrimi/,
  );
  assert.match(
    book({ patient: besa, dentist: liridona, service: pastrim, startMin: parseTime("19:30") }) ?? "",
    /nuk është brenda këtij ndërrimi/,
  );
});

test("jashtë ndërrimit dhe e diela", () => {
  assert.match(book({ patient: besa, dentist: arben, service: kontroll, startMin: parseTime("15:00") }) ?? "", /ndërrimi/);
  assert.match(book({ patient: besa, dentist: arben, service: kontroll, startMin: parseTime("07:45") }) ?? "", /ndërrimi/);
  assert.match(
    book({ patient: besa, dentist: arben, service: kontroll, startMin: parseTime("09:00"), date: sunday }) ?? "",
    /e mbyllur të dielën/,
  );
});

test("data e kaluar", () => {
  assert.match(
    book({
      patient: besa,
      dentist: arben,
      service: kontroll,
      startMin: parseTime("09:00"),
      date: "2020-01-06",
      today: "2026-12-26",
    }) ?? "",
    /datë të kaluar/,
  );
});

test("orët e lira anashkalojnë termin e zënë", () => {
  const existing: BusySlot[] = [
    { id: 1, patientId: 1, dentistId: 1, date: work, startMin: 9 * 60, endMin: 9 * 60 + 30, status: "REZERVUAR" },
  ];
  const times = freeStartTimes({
    dentist: arben,
    service: kontroll,
    date: work,
    today: "2000-01-01",
    nowMin: 0,
    existing,
  });
  assert.equal(times.includes(8 * 60), true);
  assert.equal(times.includes(8 * 60 + 45), false);
  assert.equal(times.includes(9 * 60), false);
  assert.equal(times.includes(9 * 60 + 15), false);
  assert.equal(times.includes(9 * 60 + 30), true);
});
