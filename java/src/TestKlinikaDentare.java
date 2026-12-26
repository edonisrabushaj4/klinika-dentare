import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

/**
 * Klasa TestKlinikaDentare: testues automatik (pa JUnit, vetëm Java standarde) me 11 raste testimi.
 * Çdo test krijon një menaxher të ri me të dhëna shembull, kryen veprimet dhe krahason
 * REZULTATIN E PRITUR me REZULTATIN REAL; printon "OK" ose "GABIM" për secilin hap.
 * Testet 1-7 kontrollojnë terminet; testet 8-9 kontrollojnë regjistrimin dhe kyçjen; testi 10 kontrollon fshirjen; testi 11 kontrollon kodet unike, çmimet, shënimin, kërkimin dhe totalin.
 * Datat llogariten nga data e sotme (e hëna e ardhshme, e shtuna, e diela, dje), prandaj testet punojnë çdo ditë.
 */
public class TestKlinikaDentare {
    // Numëruesit e testeve që kaluan / dështuan dhe gjendja e testit që po ekzekutohet
    private static int kaluar = 0;
    private static int dyshtuar = 0;
    private static boolean testiAktualOk;

    // Datat e testimit, të llogaritura automatikisht nga data e sotme
    private static final LocalDate E_HENA = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    private static final LocalDate E_SHTUNA = E_HENA.plusDays(5);
    private static final LocalDate E_DIELA = E_HENA.plusDays(6);
    private static final LocalDate DJE = LocalDate.now().minusDays(1);

    // Pika e nisjes: ekzekuton testet dhe kthen kodin e daljes 0 (OK) ose 1 (ka dështime)
    public static void main(String[] args) {
        boolean ok = ekzekuto();
        System.exit(ok ? 0 : 1);
    }

    /** Ekzekuton të 11 testet; kthen true vetëm nëse të gjitha kalojnë. */
    public static boolean ekzekuto() {
        kaluar = 0;
        dyshtuar = 0;
        System.out.println("==================== TESTET AUTOMATIKE ====================");
        System.out.println("Data e së hënës së ardhshme: " + E_HENA.format(Termini.FORMATI_DATES));

        test1RezervimNormal();
        test2Mbivendosja();
        test3FundiINderrimit();
        test4JashteNderrimitDheDielaPushim();
        test5TeDhenaTeDetyrueshmeDheDateEKaluar();
        test6AnulimiLiron();
        test7AnulimDheZhvendosjeTePavlefshme();
        test8Regjistrimi();
        test9Kycja();
        test10Fshirja();
        test11KodetCmimetKerkimi();

        System.out.println("===========================================================");
        System.out.println("PËRMBLEDHJE: " + kaluar + " nga 11 teste kaluan, " + dyshtuar + " dështuan.");
        return dyshtuar == 0;
    }

    // ------------------------- Menaxheri i ri për çdo test -------------------------

    // Çdo test fillon me një menaxher të ri (pa termine), që testet të mos ndikojnë njëri-tjetrin
    private static MenaxheriTermineve menaxheriRi() {
        MenaxheriTermineve m = new MenaxheriTermineve();
        m.ngarkoTeDhenaShembull();   // 4 dentistë, 6 shërbime, 5 pacientë, 0 termine
        return m;
    }

    // ------------------------- Ndihmës për raportim -------------------------

    // Ndihmësit e raportimit: fillo/perfundo hapin dhe printo "Pritet" kundrejt "Real"
    private static void fillo(int nr, String titulli, String input) {
        testiAktualOk = true;
        System.out.println();
        System.out.println("TESTI " + nr + ": " + titulli);
        System.out.println("  Input/veprimi: " + input);
    }

    private static void perfundo(int nr) {
        if (testiAktualOk) kaluar++; else dyshtuar++;
        System.out.println("  => TESTI " + nr + ": " + (testiAktualOk ? "KALOI" : "DESHTOI"));
    }

    // kontrollo(...) krahason sukses/refuzim dhe një fragment të mesazhit; kontrolloVlere(...) krahason vlera të thjeshta
    /** Krahason një rezultat me pritjen (sukses/refuzim + fragment mesazhi). */
    private static void kontrollo(String hapi, RezultatiVeprimit r, boolean pritetSukses, String fragment) {
        boolean ok = (r.isSukses() == pritetSukses) && (fragment == null || r.getMesazhi().contains(fragment));
        testiAktualOk &= ok;
        System.out.println("  - " + hapi);
        System.out.println("      Pritet: " + (pritetSukses ? "SUKSES" : "REFUZIM")
                + (fragment == null ? "" : " me mesazhin që përmban \"" + fragment + "\""));
        System.out.println("      Real  : " + r);
        System.out.println("      " + (ok ? "OK" : "GABIM"));
    }

    /** Krahason një vlerë të thjeshtë (p.sh. ora e mbarimit, numri i termineve). */
    private static void kontrolloVlere(String hapi, Object pritet, Object real) {
        boolean ok = pritet.equals(real);
        testiAktualOk &= ok;
        System.out.println("  - " + hapi);
        System.out.println("      Pritet: " + pritet);
        System.out.println("      Real  : " + real);
        System.out.println("      " + (ok ? "OK" : "GABIM"));
    }

    /** Njëlloj si kontrollo(), por për rezultatet e regjistrimit/kyçjes. */
    private static void kontrolloAut(String hapi, RezultatiAutentikimit r, boolean pritetSukses, String fragment) {
        boolean ok = (r.isSukses() == pritetSukses) && (fragment == null || r.getMesazhi().contains(fragment));
        testiAktualOk &= ok;
        System.out.println("  - " + hapi);
        System.out.println("      Pritet: " + (pritetSukses ? "SUKSES" : "REFUZIM")
                + (fragment == null ? "" : " me mesazhin që përmban \"" + fragment + "\""));
        System.out.println("      Real  : " + r);
        System.out.println("      " + (ok ? "OK" : "GABIM"));
    }

    // Shkurtesë për rezervim me ID-të e pacientit, dentistit dhe shërbimit
    private static RezultatiVeprimit rezervo(MenaxheriTermineve m, int pacientiId, int dentistiId, int sherbimiId,
                                             LocalDate data, String ora) {
        return m.rezervo(m.gjejPacient(pacientiId), m.gjejDentist(dentistiId), m.gjejSherbim(sherbimiId),
                data, LocalTime.parse(ora), MenyraRezervimit.NE_KLINIKE);
    }

    // ------------------------- Rastet -------------------------

    // Dentisti 1 = Arben Krasniqi (paradite), 2 = Liridona Berisha (pasdite), 3 = Besnik Hoxha (paradite)
    // Shërbimi 1 = Kontroll 30 min, 2 = Pastrim 45 min, 3 = Mbushje 60 min

    // TESTI 1: rast normal; rezervim në orar të lirë, kontrollon edhe orën e mbarimit të llogaritur
    private static void test1RezervimNormal() {
        fillo(1, "Rezervim normal në orar të lirë",
                "Besa Hoti rezervon Kontroll (30 min) te Dr. Arben Krasniqi, e hënë 09:00.");
        MenaxheriTermineve m = menaxheriRi();
        RezultatiVeprimit r = rezervo(m, 1, 1, 1, E_HENA, "09:00");
        kontrollo("Rezervimi në orar të lirë", r, true, "Termini u rezervua me sukses");
        kontrolloVlere("Ora e mbarimit e llogaritur", LocalTime.of(9, 30), r.getTermini() == null ? null : r.getTermini().getOraMbarimit());
        kontrolloVlere("Statusi i terminit", StatusiTerminit.REZERVUAR, r.getTermini() == null ? null : r.getTermini().getStatusi());
        perfundo(1);
    }

    // TESTI 2: mbivendosja për dentistin dhe për pacientin + rasti kufitar (fillon kur mbaron tjetri)
    private static void test2Mbivendosja() {
        fillo(2, "Mbivendosja e termineve (dentist dhe pacient)",
                "Besa ka Pastrim (45 min) te Dr. Arben 09:00-09:45. Provohen: pacient tjetër te Dr. Arben 09:15; "
                + "Besa te Dr. Besnik 09:30; pacient tjetër te Dr. Arben 09:45 (menjëherë pas mbarimit).");
        MenaxheriTermineve m = menaxheriRi();
        kontrollo("Termini fillestar Besa - Dr. Arben 09:00 (Pastrim)", rezervo(m, 1, 1, 2, E_HENA, "09:00"), true, null);
        kontrollo("Driton - Dr. Arben 09:15 (dentisti i zënë)", rezervo(m, 2, 1, 1, E_HENA, "09:15"), false, "ka tashmë termin tjetër");
        kontrollo("Besa - Dr. Besnik 09:30 (pacienti i zënë)", rezervo(m, 1, 3, 1, E_HENA, "09:30"), false, "Pacienti Besa Hoti ka tashmë termin");
        kontrollo("Driton - Dr. Arben 09:45 (kufi: fillon kur mbaron tjetri)", rezervo(m, 2, 1, 1, E_HENA, "09:45"), true, null);
        perfundo(2);
    }

    // TESTI 3: rast kufitar; termini që mbaron saktë në fund të ndërrimit pranohet, ai që e kalon refuzohet
    private static void test3FundiINderrimit() {
        fillo(3, "Termin në fund të ndërrimit (rast kufitar)",
                "Kontroll 30 min te Dr. Arben (paradite, deri 14:00) në 13:30 dhe 13:45; "
                + "Pastrim 45 min te Dr. Liridona (pasdite, deri 20:00) në 19:30.");
        MenaxheriTermineve m = menaxheriRi();
        RezultatiVeprimit r1 = rezervo(m, 1, 1, 1, E_HENA, "13:30");
        kontrollo("13:30 + 30 min = 14:00 (mbaron saktë në fund të ndërrimit)", r1, true, null);
        kontrollo("13:45 + 30 min = 14:15 (e kalon ndërrimin)", rezervo(m, 2, 1, 1, E_HENA, "13:45"), false, "nuk është brenda këtij ndërrimi");
        kontrollo("19:30 + 45 min = 20:15 (Dr. Liridona, pasdite)", rezervo(m, 3, 2, 2, E_HENA, "19:30"), false, "nuk është brenda këtij ndërrimi");
        perfundo(3);
    }

    // TESTI 4: jashtë ndërrimit të dentistit dhe dita e pushimit (e diela)
    private static void test4JashteNderrimitDheDielaPushim() {
        fillo(4, "Jashtë ndërrimit të dentistit dhe dita e pushimit",
                "Dr. Arben (paradite) në 15:00 dhe 07:45; e diela 09:00; e shtuna 09:00.");
        MenaxheriTermineve m = menaxheriRi();
        kontrollo("Dr. Arben në 15:00 (ndërrimi pasdite)", rezervo(m, 1, 1, 1, E_HENA, "15:00"), false, "nuk është brenda këtij ndërrimi");
        kontrollo("Dr. Arben në 07:45 (para fillimit të ndërrimit)", rezervo(m, 1, 1, 1, E_HENA, "07:45"), false, "nuk është brenda këtij ndërrimi");
        kontrollo("E diela " + E_DIELA.format(Termini.FORMATI_DATES) + " 09:00", rezervo(m, 1, 1, 1, E_DIELA, "09:00"), false, "e mbyllur të dielën");
        kontrollo("E shtuna " + E_SHTUNA.format(Termini.FORMATI_DATES) + " 09:00 (ditë pune)", rezervo(m, 1, 1, 1, E_SHTUNA, "09:00"), true, null);
        perfundo(4);
    }

    // TESTI 5: të dhëna të detyrueshme që mungojnë dhe datë e kaluar; asgjë nuk duhet të ruhet
    private static void test5TeDhenaTeDetyrueshmeDheDateEKaluar() {
        fillo(5, "Të dhëna të detyrueshme që mungojnë dhe datë e kaluar",
                "Pacient i ri pa emër; pacient i ri pa telefon; dentist null; rezervim për dje.");
        MenaxheriTermineve m = menaxheriRi();
        Dentisti d = m.gjejDentist(1);
        Sherbimi s = m.gjejSherbim(1);
        LocalTime ora = LocalTime.of(9, 0);
        kontrollo("Emri i pacientit bosh",
                m.rezervoMePacientTeRi("", "Krasniqi", "044 111 222", "", d, s, E_HENA, ora, MenyraRezervimit.ONLINE),
                false, "Emri i pacientit është i detyrueshëm");
        kontrollo("Telefoni i pacientit bosh",
                m.rezervoMePacientTeRi("Arta", "Krasniqi", "  ", "", d, s, E_HENA, ora, MenyraRezervimit.ONLINE),
                false, "telefonit të pacientit është i detyrueshëm");
        kontrollo("Dentisti mungon (null)",
                m.rezervo(m.gjejPacient(1), null, s, E_HENA, ora, MenyraRezervimit.NE_KLINIKE),
                false, "Dentisti është i detyrueshëm");
        kontrollo("Data e djeshme", rezervo(m, 1, 1, 1, DJE, "09:00"), false, "datë të kaluar");
        kontrolloVlere("Asnjë termin nuk u krijua (terminet aktive)", 0, m.numriTermineveAktive());
        kontrolloVlere("Asnjë pacient i ri nuk u regjistrua (pacientët gjithsej)", 5, m.getPacientet().size());
        perfundo(5);
    }

    // TESTI 6: anulimi e liron orarin për rezervim të ri
    private static void test6AnulimiLiron() {
        fillo(6, "Anulimi i terminit dhe lirimi i orarit",
                "Besa rezervon Dr. Arben e hënë 10:00; anulohet; pastaj Driton rezervon të njëjtin orar.");
        MenaxheriTermineve m = menaxheriRi();
        RezultatiVeprimit r = rezervo(m, 1, 1, 1, E_HENA, "10:00");
        kontrollo("Rezervimi fillestar", r, true, null);
        kontrollo("Rezervim i dytë para anulimit (duhet refuzuar)", rezervo(m, 2, 1, 1, E_HENA, "10:00"), false, "ka tashmë termin tjetër");
        int id = r.getTermini().getId();
        kontrollo("Anulimi i terminit #" + id, m.anuloTerminin(id), true, "u anulua");
        kontrolloVlere("Statusi pas anulimit", StatusiTerminit.ANULUAR, m.gjejTermin(id).getStatusi());
        kontrollo("Rezervim i ri në të njëjtin orar (Driton)", rezervo(m, 2, 1, 1, E_HENA, "10:00"), true, null);
        perfundo(6);
    }

    // TESTI 7: anulim/zhvendosje e pavlefshme dhe zhvendosje e vlefshme
    private static void test7AnulimDheZhvendosjeTePavlefshme() {
        fillo(7, "Anulim/zhvendosje e pavlefshme dhe zhvendosje e vlefshme",
                "Anulim i terminit #9999; anulim i dyfishtë; zhvendosje e terminit të anuluar; "
                + "zhvendosje në orar të zënë; zhvendosje në orar të lirë.");
        MenaxheriTermineve m = menaxheriRi();
        int idA = rezervo(m, 1, 1, 1, E_HENA, "09:00").getTermini().getId();   // do të anulohet
        int idB = rezervo(m, 2, 1, 1, E_HENA, "11:00").getTermini().getId();   // do të zhvendoset
        kontrollo("Anulim i terminit që nuk ekziston (#9999)", m.anuloTerminin(9999), false, "nuk ekziston");
        kontrollo("Anulimi i parë i terminit #" + idA, m.anuloTerminin(idA), true, null);
        kontrollo("Anulimi i dytë i terminit #" + idA, m.anuloTerminin(idA), false, "tashmë i anuluar");
        kontrollo("Zhvendosje e terminit të anuluar #" + idA, m.zhvendosTerminin(idA, E_HENA, LocalTime.of(12, 0)), false, "nuk mund të zhvendoset");
        kontrollo("Zhvendos #" + idB + " në 09:00 (orar i lirë pas anulimit të #" + idA + ")", m.zhvendosTerminin(idB, E_HENA, LocalTime.of(9, 0)), true, "u zhvendos me sukses");
        int idC = rezervo(m, 3, 1, 1, E_HENA, "10:00").getTermini().getId();
        kontrollo("Zhvendos #" + idC + " në 09:15 (zënë nga #" + idB + " 09:00-09:30)", m.zhvendosTerminin(idC, E_HENA, LocalTime.of(9, 15)), false, "Zhvendosja u refuzua");
        perfundo(7);
    }

    // TESTI 8: regjistrimi (Register); i vlefshëm dhe i refuzuar (username i zënë, fjalëkalim i shkurtër, fusha bosh)
    private static void test8Regjistrimi() {
        fillo(8, "Regjistrimi i përdoruesit (Register)",
                "Regjistrim i vlefshëm i pacientit Arta Gashi (arta / sekret123); username i zënë (edhe me shkronja të mëdha); "
                + "fjalëkalim me 7 karaktere; fjalëkalim me 8 karaktere; username bosh; telefon bosh.");
        MenaxheriTermineve m = menaxheriRi();
        MenaxheriPerdoruesve u = new MenaxheriPerdoruesve(m);
        u.ngarkoLlogaritDemo();   // recepsioni dhe edonis (edonis shton një pacient të ri)
        int pacientetPara = m.getPacientet().size();
        kontrolloAut("Regjistrim i vlefshëm: Arta Gashi, arta / sekret123",
                u.regjistro("Arta", "Gashi", "044 321 654", "arta@example.com", "arta", "sekret123"),
                true, "Regjistrimi u krye me sukses");
        kontrolloVlere("Pacienti u shtua edhe te MenaxheriTermineve (pacientët pas regjistrimit)", pacientetPara + 1, m.getPacientet().size());
        kontrolloAut("Username i zënë (\"ARTA\" ≡ \"arta\")",
                u.regjistro("Besnik", "Gashi", "044 777 888", "", "ARTA", "tjeter123"), false, "është i zënë");
        // Rregulli i ri: fjalëkalimi duhet të ketë të paktën 8 karaktere; 7 karaktere refuzohen
        kontrolloAut("Fjalëkalim me 7 karaktere (\"1234567\") - nën kufirin prej 8",
                u.regjistro("Lura", "Hasani", "044 888 999", "", "lura", "1234567"), false, "të paktën 8 karaktere");
        // Kufiri: saktësisht 8 karaktere pranohet
        kontrolloAut("Fjalëkalim me saktësisht 8 karaktere (\"lura1234\") - kufiri i lejuar",
                u.regjistro("Lura", "Hasani", "044 888 999", "", "lura", "lura1234"), true, "Regjistrimi u krye me sukses");
        kontrolloAut("Username bosh",
                u.regjistro("Lura", "Hasani", "044 888 999", "", "  ", "lura1234"), false, "Username është i detyrueshëm");
        kontrolloAut("Telefoni bosh",
                u.regjistro("Lura", "Hasani", "", "", "lura2", "lura1234"), false, "telefonit të pacientit është i detyrueshëm");
        kontrolloVlere("Vetëm dy regjistrimet e vlefshme shtuan pacientë (pacientët gjithsej)", pacientetPara + 2, m.getPacientet().size());
        perfundo(8);
    }

    // TESTI 9: kyçja (Login); e saktë për të dy rolet dhe e refuzuar (fjalëkalim i gabuar, username i panjohur, fusha bosh)
    private static void test9Kycja() {
        fillo(9, "Kyçja (Login): e suksesshme dhe e refuzuar",
                "Kyçje me recepsioni / klinika123; edonis / pacienti123; fjalëkalim i gabuar; username që nuk ekziston; "
                + "fusha bosh; kyçje me llogarinë e sapo-regjistruar.");
        MenaxheriTermineve m = menaxheriRi();
        MenaxheriPerdoruesve u = new MenaxheriPerdoruesve(m);
        u.ngarkoLlogaritDemo();
        RezultatiAutentikimit r1 = u.kycu("recepsioni", "klinika123");
        kontrolloAut("Recepsionisti: recepsioni / klinika123", r1, true, "Mirësevini");
        kontrolloVlere("Roli i kyçur", RoliPerdoruesit.RECEPSIONIST, r1.getPerdoruesi() == null ? null : r1.getPerdoruesi().getRoli());
        RezultatiAutentikimit r2 = u.kycu("edonis", "pacienti123");
        kontrolloAut("Pacienti: edonis / pacienti123", r2, true, "Mirësevini");
        kontrolloVlere("Roli i kyçur", RoliPerdoruesit.PACIENT, r2.getPerdoruesi() == null ? null : r2.getPerdoruesi().getRoli());
        kontrolloAut("Fjalëkalim i gabuar (edonis / gabim123)", u.kycu("edonis", "gabim123"), false, "Username ose fjalëkalim i pasaktë");
        kontrolloAut("Username që nuk ekziston (askush / klinika123)", u.kycu("askush", "klinika123"), false, "Username ose fjalëkalim i pasaktë");
        kontrolloAut("Fusha bosh (username bosh, fjalëkalim bosh)", u.kycu("", ""), false, "janë të detyrueshëm");
        u.regjistro("Arta", "Gashi", "044 321 654", "", "arta", "sekret123");
        kontrolloAut("Kyçje me llogarinë e sapo-regjistruar (arta / sekret123)", u.kycu("arta", "sekret123"), true, "Mirësevini");
        // Kyçja me EMAIL (në vend të username-it), pa dallim shkronjash
        kontrolloAut("Kyçje me email: recepsioni@test.com / klinika123", u.kycu("recepsioni@test.com", "klinika123"), true, "Mirësevini");
        kontrolloAut("Kyçje me email me shkronja të mëdha: EDONIS@TEST.COM / pacienti123", u.kycu("EDONIS@TEST.COM", "pacienti123"), true, "Mirësevini");
        kontrolloAut("Kyçje me email, por fjalëkalim i gabuar", u.kycu("edonis@test.com", "gabim123"), false, "i pasaktë");
        kontrolloAut("Email që nuk ekziston (askush@test.com)", u.kycu("askush@test.com", "klinika123"), false, "i pasaktë");
        kontrolloAut("Regjistrim me email të zënë (EDONIS@test.com)",
                u.regjistro("Tjetri", "Njeri", "044 111 000", "EDONIS@test.com", "tjetri", "fjalekalim1"), false, "është i zënë");
        perfundo(9);
    }

    // TESTI 10: fshirja e terminit; termini zhduket nga lista kryesore, ruhet te "Terminet e fshira" dhe orari lirohet
    private static void test10Fshirja() {
        fillo(10, "Fshirja e terminit dhe lista e termineve të fshira",
                "Besa rezervon Dr. Arben e hënë 10:00 (termini #1); fshihet #1; kontrollohet lista kryesore dhe lista e fshira; "
                + "Driton rezervon të njëjtin orar; fshihet ID që nuk ekziston (#999); fshihet sërish #1.");
        MenaxheriTermineve m = menaxheriRi();
        int id = rezervo(m, 1, 1, 1, E_HENA, "10:00").getTermini().getId();
        kontrollo("Fshirja e terminit #" + id, m.fshiTerminin(id), true, "u fshi");
        kontrolloVlere("Termini nuk është më në listën kryesore (numri i termineve)", 0, m.getTeGjithaTerminet().size());
        kontrolloVlere("Termini është te lista e termineve të fshira (numri)", 1, m.getTerminetEFshira().size());
        kontrolloVlere("Statusi i terminit të fshirë", StatusiTerminit.FSHIRE,
                m.getTerminetEFshira().isEmpty() ? null : m.getTerminetEFshira().get(0).getStatusi());
        kontrolloVlere("Lista e fshira e pacientit Besa (terminet e saj të fshira)", 1, m.getTerminetEFshiraPerPacient(1).size());
        kontrolloVlere("Lista e fshira e pacientit Driton (nuk ka fshirë asgjë)", 0, m.getTerminetEFshiraPerPacient(2).size());
        kontrollo("Rezervim i ri në orarin e liruar (Driton, 10:00)", rezervo(m, 2, 1, 1, E_HENA, "10:00"), true, null);
        kontrollo("Fshirje e terminit që nuk ekziston (#999)", m.fshiTerminin(999), false, "nuk ekziston");
        kontrollo("Fshirje e dytë e terminit #" + id + " (tashmë i fshirë)", m.fshiTerminin(id), false, "nuk ekziston");
        perfundo(10);
    }

    // TESTI 11: kodet unike (TRM/PAC/DNT/SHB), çmimi dhe përshkrimi i shërbimit, shënimi i vizitës, kërkimi/filtrimi dhe totali në euro
    private static void test11KodetCmimetKerkimi() {
        fillo(11, "Kodet unike, çmimet, shënimi i vizitës, kërkimi dhe totali në euro",
                "Besa rezervon Kontroll (15 €) me shënim “Dhimbje në dhëmballën e djathtë”; Driton rezervon Pastrim (30 €) pa shënim; "
                + "Elira rezervon Mbushje (40 €) dhe e anulon; kontrollohen kodet, çmimet, kërkimi sipas kodit/emrit/statusit dhe totali.");
        MenaxheriTermineve m = menaxheriRi();
        String viti = String.valueOf(java.time.Year.now().getValue());
        String shenimi = "Dhimbje në dhëmballën e djathtë";
        RezultatiVeprimit r1 = m.rezervo(m.gjejPacient(1), m.gjejDentist(1), m.gjejSherbim(1), E_HENA,
                LocalTime.of(9, 0), MenyraRezervimit.NE_KLINIKE, shenimi);
        kontrollo("Rezervim me shënim të vizitës", r1, true, "Termini u rezervua me sukses");
        Termini t1 = r1.getTermini();
        int id2 = rezervo(m, 2, 1, 2, E_HENA, "10:00").getTermini().getId();   // pa shënim
        int id3 = rezervo(m, 3, 2, 3, E_HENA, "15:00").getTermini().getId();
        kontrolloVlere("Kodi unik i terminit të parë", "TRM-" + viti + "-0001", t1 == null ? null : t1.getKodiUnik());
        kontrolloVlere("Kodi unik i terminit të dytë", "TRM-" + viti + "-0002", m.gjejTermin(id2).getKodiUnik());
        kontrolloVlere("Shënimi i vizitës ruhet", shenimi, t1 == null ? null : t1.getShenimi());
        kontrolloVlere("Termini pa shënim ka shënim bosh", "", m.gjejTermin(id2).getShenimi());
        kontrolloVlere("Kodi unik i pacientit #1", "PAC-001", m.gjejPacient(1).getKodiUnik());
        kontrolloVlere("Kodi unik i dentistit #2", "DNT-002", m.gjejDentist(2).getKodiUnik());
        kontrolloVlere("Kodi unik i shërbimit #2", "SHB-002", m.gjejSherbim(2).getKodiUnik());
        kontrolloVlere("Çmimi i formatuar i shërbimit Pastrim", "30.00 €", m.gjejSherbim(2).getCmimiFormatuar());
        kontrolloVlere("Përshkrimi i shërbimit Pastrim", "Heqja e gurëzave me ultrazë, pastrim i thellë dhe lustrim",
                m.gjejSherbim(2).getPershkrimi());
        kontrolloVlere("Totali në euro i 3 termineve aktive (15 + 30 + 40)", 85.0, m.llogaritTotalinEuro(m.getTeGjithaTerminet()));
        kontrollo("Anulimi i terminit #" + id3, m.anuloTerminin(id3), true, "u anulua");
        kontrolloVlere("Totali pas anulimit (vetëm aktivët: 15 + 30)", 45.0, m.llogaritTotalinEuro(m.getTeGjithaTerminet()));
        kontrolloVlere("Kërkim sipas kodit unik (TRM-" + viti + "-0002)", 1, m.kerkoTermine("TRM-" + viti + "-0002", null).size());
        kontrolloVlere("Kërkim sipas emrit të pacientit (“besa”, pa dallim shkronjash)", 1, m.kerkoTermine("besa", null).size());
        kontrolloVlere("Kërkim sipas emrit të dentistit (“Arben”)", 2, m.kerkoTermine("Arben", null).size());
        kontrolloVlere("Kërkim sipas shërbimit (“pastrim”)", 1, m.kerkoTermine("pastrim", null).size());
        kontrolloVlere("Filtër sipas statusit ANULUAR", 1, m.kerkoTermine("", StatusiTerminit.ANULUAR).size());
        kontrolloVlere("Filtër sipas statusit REZERVUAR", 2, m.kerkoTermine(null, StatusiTerminit.REZERVUAR).size());
        kontrolloVlere("Kërkim që nuk ka përputhje (“xyz”)", 0, m.kerkoTermine("xyz", null).size());
        perfundo(11);
    }
}
