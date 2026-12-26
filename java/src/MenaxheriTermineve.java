import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Klasa MenaxheriTermineve: klasa KRYESORE e modulit "Caktimi i termineve".
 * Mban listat e pacientëve, dentistëve, shërbimeve dhe termineve dhe zbaton TË GJITHA rregullat e biznesit:
 *   1) dy ndërrime (paradite 08-14, pasdite 14-20) dhe e diela pushim;
 *   2) termini brenda ndërrimit të dentistit (edhe ora e mbarimit);
 *   3) pa mbivendosje për dentistin dhe pa mbivendosje për pacientin;
 *   4) të dhëna të detyrueshme dhe pa datë/orë të kaluar;
 *   5) anulimi e liron orarin.
 * Çdo veprim kthen një {@link RezultatiVeprimit} me mesazh të qartë (sukses ose arsyen e refuzimit).
 * Menuja (KlinikaDentareApp) nuk ka rregulla; ajo thjesht e thërret këtë klasë.
 */
public class MenaxheriTermineve {
    // Listat ku ruhen të dhënat (në memorie, pa bazë të dhënash)
    private final List<Pacienti> pacientet = new ArrayList<>();
    private final List<Dentisti> dentistet = new ArrayList<>();
    private final List<Sherbimi> sherbimet = new ArrayList<>();
    private final List<Termini> terminet = new ArrayList<>();
    // Terminet e fshira: hiqen nga lista kryesore, por ruhen këtu që të dihet cilat termine u fshinë
    private final List<Termini> terminetEFshira = new ArrayList<>();

    // Numëruesit e ID-ve: çdo objekt i ri merr numrin e radhës (1, 2, 3, ...)
    private int idPacientiRradhes = 1;
    private int idDentistiRradhes = 1;
    private int idSherbimiRradhes = 1;
    private int idTerminiRradhes = 1;

    // ------------------------------------------------------------------
    // Të dhëna shembull
    // ------------------------------------------------------------------

    // Të dhëna shembull (të sajuara) që programi të ketë çfarë të shfaqë që në fillim.
    /** Ngarkon dentistë, shërbime dhe pacientë të sajuar (pa termine). */
    public void ngarkoTeDhenaShembull() {
        // 4 dentistë: dy në ndërrimin e paradites dhe dy në atë të pasdites
        shtoDentist("Arben", "Krasniqi", "Stomatologji e përgjithshme", Nderrimi.PARADITE);
        shtoDentist("Liridona", "Berisha", "Ortodonci", Nderrimi.PASDITE);
        shtoDentist("Besnik", "Hoxha", "Endodonci", Nderrimi.PARADITE);
        shtoDentist("Vlora", "Gashi", "Kirurgji orale", Nderrimi.PASDITE);

        // 6 shërbime me kohëzgjatje (minuta) dhe çmim (euro)
        // (secili ka edhe përshkrimin: çfarë përfshin trajtimi, që pacienti ta dijë çfarë paguan)
        shtoSherbim("Kontroll i përgjithshëm", 30, 15.0,
                "Kontroll i përgjithshëm i dhëmbëve, kontroll i kariesit dhe këshillim dentar");
        shtoSherbim("Pastrim i dhëmbëve", 45, 30.0,
                "Heqja e gurëzave me ultrazë, pastrim i thellë dhe lustrim");
        shtoSherbim("Mbushje", 60, 40.0,
                "Mbushje estetike kompozite për trajtimin e kariesit");
        shtoSherbim("Heqje dhëmbi", 45, 35.0,
                "Nxjerrje e dhëmbit me anestezi lokale dhe kujdes pas intervenimit");
        shtoSherbim("Trajtim kanali", 90, 120.0,
                "Trajtim i nervit/kanalit të rrënjës dhe mbyllje e plotë");
        shtoSherbim("Zbardhim", 60, 90.0,
                "Zbardhim profesional estetik me xhel dentar");

        // 5 pacientë shembull
        shtoPacient("Besa", "Hoti", "044 123 456", "besa.hoti@example.com");
        shtoPacient("Driton", "Morina", "049 765 432", "");
        shtoPacient("Elira", "Shala", "045 222 333", "elira.shala@example.com");
        shtoPacient("Gentrit", "Rama", "044 999 888", "");
        shtoPacient("Medina", "Kelmendi", "049 111 222", "medina.k@example.com");
    }

    /** Shton disa termine shembull në ditët e ardhshme të punës (për demonstrim). */
    public void ngarkoTermineShembull() {
        // Datat llogariten nga sot, që demonstrimi të punojë në çdo ditë (e diela anashkalohet)
        LocalDate dita1 = ditaEPareEPunes(LocalDate.now().plusDays(1));
        LocalDate dita2 = ditaEPareEPunes(dita1.plusDays(1));
        rezervo(gjejPacient(1), gjejDentist(1), gjejSherbim(1), dita1, LocalTime.of(9, 0), MenyraRezervimit.NE_KLINIKE, "Kontroll rutinë");
        rezervo(gjejPacient(2), gjejDentist(2), gjejSherbim(2), dita1, LocalTime.of(15, 0), MenyraRezervimit.ONLINE, "Gurëza dhe ngjyrosje nga kafeja");
        rezervo(gjejPacient(3), gjejDentist(3), gjejSherbim(5), dita2, LocalTime.of(10, 30), MenyraRezervimit.ONLINE, "Dhimbje në dhëmballën e djathtë");
    }

    // ------------------------------------------------------------------
    // Menaxhimi i listave bazë
    // ------------------------------------------------------------------

    // Metodat shto...: krijojnë objektin me ID të radhës dhe e shtojnë në listën përkatëse.
    // Pacienti validohet në konstruktor; nëse ka gabim, hidhet përjashtim dhe asgjë nuk shtohet.
    public Pacienti shtoPacient(String emri, String mbiemri, String telefoni, String email) {
        Pacienti p = new Pacienti(idPacientiRradhes, emri, mbiemri, telefoni, email); // mund të hedhë përjashtim
        idPacientiRradhes++;
        pacientet.add(p);
        return p;
    }

    public Dentisti shtoDentist(String emri, String mbiemri, String specializimi, Nderrimi nderrimi) {
        Dentisti d = new Dentisti(idDentistiRradhes++, emri, mbiemri, specializimi, nderrimi);
        dentistet.add(d);
        return d;
    }

    public Sherbimi shtoSherbim(String emri, int minuta, double cmimi) {
        return shtoSherbim(emri, minuta, cmimi, "");
    }

    // Versioni me përshkrim (çfarë përfshin trajtimi)
    public Sherbimi shtoSherbim(String emri, int minuta, double cmimi, String pershkrimi) {
        Sherbimi s = new Sherbimi(idSherbimiRradhes++, emri, minuta, cmimi, pershkrimi);
        sherbimet.add(s);
        return s;
    }

    // Kthejmë KOPJE të listave, që jashtë klasës askush të mos i ndryshojë direkt (enkapsulim).
    public List<Pacienti> getPacientet() { return new ArrayList<>(pacientet); }
    public List<Dentisti> getDentistet() { return new ArrayList<>(dentistet); }
    public List<Sherbimi> getSherbimet() { return new ArrayList<>(sherbimet); }

    // Metodat gjej...: kërkojnë sipas ID-së dhe kthejnë null nëse nuk ekziston objekti.
    public Pacienti gjejPacient(int id) {
        for (Pacienti p : pacientet) if (p.getId() == id) return p;
        return null;
    }

    public Dentisti gjejDentist(int id) {
        for (Dentisti d : dentistet) if (d.getId() == id) return d;
        return null;
    }

    public Sherbimi gjejSherbim(int id) {
        for (Sherbimi s : sherbimet) if (s.getId() == id) return s;
        return null;
    }

    public Termini gjejTermin(int id) {
        for (Termini t : terminet) if (t.getId() == id) return t;
        return null;
    }

    // Ndihmëse: gjen pacientin që ka të njëjtin numër telefoni.
    private Pacienti gjejPacientSipasTelefonit(String telefoni) {
        for (Pacienti p : pacientet) if (p.getTelefoni().equals(telefoni.trim())) return p;
        return null;
    }

    // ------------------------------------------------------------------
    // Rezervimi
    // ------------------------------------------------------------------

    /**
     * Rezervon një termin për pacient që mund të mos jetë regjistruar ende.
     * Nëse ekziston pacient me të njëjtin telefon, përdoret ai; përndryshe krijohet i ri.
     * Të dhënat e pavlefshme të pacientit kthehen si mesazh refuzimi (jo si crash).
     */
    public RezultatiVeprimit rezervoMePacientTeRi(String emri, String mbiemri, String telefoni, String email,
                                                  Dentisti dentisti, Sherbimi sherbimi,
                                                  LocalDate data, LocalTime ora, MenyraRezervimit menyra) {
        return rezervoMePacientTeRi(emri, mbiemri, telefoni, email, dentisti, sherbimi, data, ora, menyra, "");
    }

    /** Njëlloj si më lart, por me shënim opsional të vizitës (çfarë duhet rregulluar). */
    public RezultatiVeprimit rezervoMePacientTeRi(String emri, String mbiemri, String telefoni, String email,
                                                  Dentisti dentisti, Sherbimi sherbimi,
                                                  LocalDate data, LocalTime ora, MenyraRezervimit menyra,
                                                  String shenimi) {
        // Hapi 1: gjejmë pacientin sipas telefonit ose e krijojmë të ri (por ende pa e regjistruar)
        Pacienti pacienti;
        try {
            Pacienti ekzistues = (telefoni == null) ? null : gjejPacientSipasTelefonit(telefoni);
            if (ekzistues != null) {
                pacienti = ekzistues;
            } else {
                // krijojmë objektin vetëm për validim; regjistrohet nëse rezervimi pranohet
                pacienti = new Pacienti(idPacientiRradhes, emri, mbiemri, telefoni, email);
            }
        } catch (IllegalArgumentException e) {
            return RezultatiVeprimit.deshtim("Të dhënat e pacientit nuk janë valide: " + e.getMessage());
        }
        // Hapi 2: rezervojmë; pacienti i ri regjistrohet VETËM nëse rezervimi pranohet
        boolean riJoRegjistruar = !pacientet.contains(pacienti);
        RezultatiVeprimit rezultati = rezervo(pacienti, dentisti, sherbimi, data, ora, menyra, shenimi);
        if (rezultati.isSukses() && riJoRegjistruar) {
            pacientet.add(pacienti);
            idPacientiRradhes++;
        }
        return rezultati;
    }

    /** Rezervon një termin për pacient ekzistues, pasi i kalon të gjitha rregullat. */
    public RezultatiVeprimit rezervo(Pacienti pacienti, Dentisti dentisti, Sherbimi sherbimi,
                                     LocalDate data, LocalTime ora, MenyraRezervimit menyra) {
        // Versioni pa shënim: thërret versionin e plotë me shënim bosh, që asgjë ekzistuese të mos prishet
        return rezervo(pacienti, dentisti, sherbimi, data, ora, menyra, "");
    }

    /** Rezervon një termin me shënim opsional të vizitës (p.sh. "Dhimbje në dhëmballën e djathtë"). */
    public RezultatiVeprimit rezervo(Pacienti pacienti, Dentisti dentisti, Sherbimi sherbimi,
                                     LocalDate data, LocalTime ora, MenyraRezervimit menyra, String shenimi) {
        // Të gjitha rregullat kontrollohen në një vend të vetëm: kontrolloRregullat.
        // Nëse kthen tekst, ai është arsyeja e refuzimit; nëse kthen null, kërkesa është e vlefshme.
        String gabimi = kontrolloRregullat(pacienti, dentisti, sherbimi, data, ora, menyra, null);
        if (gabimi != null) {
            return RezultatiVeprimit.deshtim(gabimi);
        }
        // Krijojmë terminin (statusi fillestar: REZERVUAR) dhe e shtojmë në listë
        Termini termini = new Termini(idTerminiRradhes++, pacienti, dentisti, sherbimi, data, ora, menyra, shenimi);
        terminet.add(termini);
        return RezultatiVeprimit.sukses("Termini u rezervua me sukses: " + termini, termini);
    }

    /**
     * Zbaton të gjitha rregullat e biznesit. Kthen tekstin e gabimit të parë të gjetur,
     * ose null nëse kërkesa është e vlefshme. Parametri {@code përjashto} përdoret te zhvendosja,
     * që termini të mos krahasohet me veten e tij.
     */
    private String kontrolloRregullat(Pacienti pacienti, Dentisti dentisti, Sherbimi sherbimi,
                                      LocalDate data, LocalTime ora, MenyraRezervimit menyra,
                                      Termini perjashto) {
        // ---- RREGULLI: të dhënat e detyrueshme (asnjë fushë nuk mund të mungojë) ----
        if (pacienti == null) return "Pacienti është i detyrueshëm.";
        if (dentisti == null) return "Dentisti është i detyrueshëm.";
        if (sherbimi == null) return "Shërbimi është i detyrueshëm.";
        if (data == null) return "Data është e detyrueshme.";
        if (ora == null) return "Ora e fillimit është e detyrueshme.";
        if (menyra == null) return "Mënyra e rezervimit është e detyrueshme.";

        // ---- RREGULLI: nuk lejohet rezervim në datë të kaluar, as në orë që ka kaluar sot ----
        LocalDate sot = LocalDate.now();
        if (data.isBefore(sot)) {
            return "Nuk lejohet rezervim në datë të kaluar (" + data.format(Termini.FORMATI_DATES) + ").";
        }
        if (data.equals(sot) && LocalDateTime.of(data, ora).isBefore(LocalDateTime.now())) {
            return "Nuk lejohet rezervim në orë që ka kaluar (" + ora + ").";
        }

        // ---- RREGULLI: e diela është ditë pushimi (klinika punon e hënë-e shtunë) ----
        if (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return "Klinika është e mbyllur të dielën (" + data.format(Termini.FORMATI_DATES) + ").";
        }

        // ---- RREGULLI: termini duhet të jetë brenda ndërrimit të dentistit, edhe ora e mbarimit ----
        // Ora e mbarimit = ora e fillimit + kohëzgjatja e shërbimit (p.sh. 13:45 + 30 min = 14:15)
        LocalTime mbarimi = ora.plusMinutes(sherbimi.getKohezgjatjaMinuta());
        Nderrimi nderrimi = dentisti.getNderrimi();
        // Rast ekstrem: nëse mbarimi del "përpara" fillimit, termini ka kaluar mesnatën
        boolean kaloMesaneten = mbarimi.isBefore(ora);   // p.sh. 23:30 + 60 min kalon në 00:30
        if (kaloMesaneten || !nderrimi.pranon(ora, mbarimi)) {
            return dentisti.getEmriPlote() + " punon në ndërrimin " + nderrimi + ". Termini " + ora + "-" + mbarimi
                    + " (" + sherbimi.getKohezgjatjaMinuta() + " min) nuk është brenda këtij ndërrimi.";
        }

        // ---- RREGULLI: pa mbivendosje për dentistin dhe pacientin (vetëm termine aktive REZERVUAR) ----
        // Kalojmë terminet ekzistuese; anashkalojmë terminin që po zhvendoset dhe ato jo-aktive (të anuluara)
        for (Termini t : terminet) {
            if (t == perjashto || !t.eshteAktiv()) continue;
            // Nëse nuk mbivendoset në kohë, nuk ka problem
            if (!t.mbivendosetMe(data, ora, mbarimi)) continue;
            // Mbivendosje + i njëjti dentist => dentisti është i zënë
            if (t.getDentisti().getId() == dentisti.getId()) {
                return dentisti.getEmriPlote() + " ka tashmë termin tjetër në këtë orar ("
                        + t.getOraFillimit() + "-" + t.getOraMbarimit() + ").";
            }
            // Mbivendosje + i njëjti pacient => pacienti ka tashmë një termin tjetër në atë orar
            if (t.getPacienti().getId() == pacienti.getId()) {
                return "Pacienti " + pacienti.getEmriPlote() + " ka tashmë termin tjetër në këtë orar ("
                        + t.getOraFillimit() + "-" + t.getOraMbarimit() + ").";
            }
        }
        // Asnjë rregull nuk u shkel: null = kërkesa është e vlefshme
        return null;
    }

    // ------------------------------------------------------------------
    // Anulimi, zhvendosja, përfundimi
    // ------------------------------------------------------------------

    // Anulimi: ndryshon vetëm statusin në ANULUAR. Orari lirohet vetvetiu, sepse kontrolli i mbivendosjes
    // injoron çdo termin që nuk është REZERVUAR. Refuzohet nëse termini nuk ekziston ose është anuluar më parë.
    /** Anulon një termin aktiv; intervali lirohet menjëherë sepse vetëm terminet REZERVUAR zënë orar. */
    public RezultatiVeprimit anuloTerminin(int id) {
        Termini t = gjejTermin(id);
        if (t == null) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " nuk ekziston.");
        }
        if (t.getStatusi() == StatusiTerminit.ANULUAR) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " është tashmë i anuluar.");
        }
        if (t.getStatusi() == StatusiTerminit.PERFUNDUAR) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " është përfunduar dhe nuk mund të anulohet.");
        }
        t.anulo();
        return RezultatiVeprimit.sukses("Termini #" + id + " u anulua. Orari u lirua.", t);
    }

    // Zhvendosja: përdor të njëjtat rregulla si rezervimi; termini nuk krahasohet me veten (parametri perjashto).
    /** Zhvendos një termin aktiv në datë/orë të re, duke kontrolluar të njëjtat rregulla. */
    public RezultatiVeprimit zhvendosTerminin(int id, LocalDate dataRe, LocalTime oraRe) {
        Termini t = gjejTermin(id);
        if (t == null) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " nuk ekziston.");
        }
        if (!t.eshteAktiv()) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " është " + t.getStatusi().getEtiketa().toLowerCase()
                    + " dhe nuk mund të zhvendoset.");
        }
        String gabimi = kontrolloRregullat(t.getPacienti(), t.getDentisti(), t.getSherbimi(),
                dataRe, oraRe, t.getMenyraRezervimit(), t);
        if (gabimi != null) {
            return RezultatiVeprimit.deshtim("Zhvendosja u refuzua: " + gabimi);
        }
        t.zhvendos(dataRe, oraRe);
        return RezultatiVeprimit.sukses("Termini u zhvendos me sukses: " + t, t);
    }

    // Shënon një termin aktiv si PERFUNDUAR (vizita u krye).
    public RezultatiVeprimit perfundoTerminin(int id) {
        Termini t = gjejTermin(id);
        if (t == null) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " nuk ekziston.");
        }
        if (!t.eshteAktiv()) {
            return RezultatiVeprimit.deshtim("Termini #" + id + " nuk është aktiv.");
        }
        t.perfundo();
        return RezultatiVeprimit.sukses("Termini #" + id + " u shënua si i përfunduar.", t);
    }

    // ------------------------------------------------------------------
    // Fshirja e terminit
    // ------------------------------------------------------------------

    /**
     * Fshin një termin: e heq nga lista kryesore e termineve dhe e kalon te lista e termineve të fshira.
     * Ndryshimi nga anulimi: termini i anuluar mbetet në listë me status ANULUAR, ndërsa termini i fshirë
     * nuk shfaqet më në listën kryesore. Në të dyja rastet orari lirohet menjëherë për rezervime të reja,
     * sepse terminet e fshira nuk janë më në listën që kontrollohet për mbivendosje.
     * Mund të fshihen termine me çdo status (Rezervuar, Anuluar, Përfunduar).
     */
    public RezultatiVeprimit fshiTerminin(int terminiId) {
        // 1) Gjejmë terminin; nëse nuk ekziston (ose është fshirë më parë) kthejmë gabim
        Termini t = gjejTermin(terminiId);
        if (t == null) {
            return RezultatiVeprimit.deshtim("Termini #" + terminiId + " nuk ekziston.");
        }
        // 2) E heqim nga lista kryesore
        terminet.remove(t);
        // 3) E shënojmë si të fshirë dhe e ruajmë te lista e termineve të fshira
        t.fshi();
        terminetEFshira.add(t);
        return RezultatiVeprimit.sukses("Termini #" + terminiId + " u fshi me sukses.", t);
    }

    /** Të gjitha terminet e fshira (për recepsionistin), kopje që lista e brendshme të mos ndryshohet nga jashtë. */
    public List<Termini> getTerminetEFshira() {
        return renditur(new ArrayList<>(terminetEFshira));
    }

    /** Vetëm terminet e fshira të një pacienti (për pacientin e kyçur). */
    public List<Termini> getTerminetEFshiraPerPacient(int pacientiId) {
        List<Termini> rezultat = new ArrayList<>();
        for (Termini t : terminetEFshira) if (t.getPacienti().getId() == pacientiId) rezultat.add(t);
        return renditur(rezultat);
    }

    /** Kontrollon nëse një termin i fshirë i përket pacientit të dhënë. */
    public boolean eshteTerminIFshireIPacientit(int terminiId, int pacientiId) {
        for (Termini t : terminetEFshira) {
            if (t.getId() == terminiId && t.getPacienti().getId() == pacientiId) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Listime dhe orare të lira
    // ------------------------------------------------------------------

    // Renditja e listave: sipas datës dhe pastaj sipas orës së fillimit
    private List<Termini> renditur(List<Termini> lista) {
        lista.sort(Comparator.comparing(Termini::getData).thenComparing(Termini::getOraFillimit));
        return lista;
    }

    // Listimet: të gjitha terminet, sipas dentistit, sipas datës
    /** Emër alternativ për listoTeGjitha(): të gjitha terminet (pa ato të fshira). */
    public List<Termini> getTeGjithaTerminet() { return listoTeGjitha(); }

    public List<Termini> listoTeGjitha() {
        return renditur(new ArrayList<>(terminet));
    }

    public List<Termini> listoSipasDentistit(int dentistiId) {
        List<Termini> rezultat = new ArrayList<>();
        for (Termini t : terminet) if (t.getDentisti().getId() == dentistiId) rezultat.add(t);
        return renditur(rezultat);
    }

    public List<Termini> listoSipasDates(LocalDate data) {
        List<Termini> rezultat = new ArrayList<>();
        for (Termini t : terminet) if (t.getData().equals(data)) rezultat.add(t);
        return renditur(rezultat);
    }

    /** Terminet e një pacienti (për pacientin e kyçur), të renditura sipas datës dhe orës. */
    public List<Termini> listoSipasPacientit(int pacientiId) {
        List<Termini> rezultat = new ArrayList<>();
        for (Termini t : terminet) if (t.getPacienti().getId() == pacientiId) rezultat.add(t);
        return renditur(rezultat);
    }

    // ------------------------------------------------------------------
    // Kërkimi, filtrimi dhe totali në euro
    // ------------------------------------------------------------------

    /**
     * Kërkon dhe filtron terminet (lista kryesore, pa ato të fshira).
     * {@code fjala}: kërkohet (pa dallim shkronjash të mëdha/vogla) te kodi unik (TRM-2026-0001),
     * emri i pacientit, emri i dentistit, emri i shërbimit dhe shënimi; bosh = pa kërkim.
     * {@code statusi}: nëse nuk është null, mbahen vetëm terminet me atë status.
     */
    public List<Termini> kerkoTermine(String fjala, StatusiTerminit statusi) {
        return kerkoNeListe(listoTeGjitha(), fjala, statusi);
    }

    /** Njëlloj si kerkoTermine, por brenda një liste të dhënë (p.sh. vetëm terminet e një pacienti). */
    public List<Termini> kerkoNeListe(List<Termini> burimi, String fjala, StatusiTerminit statusi) {
        String q = fjala == null ? "" : fjala.trim().toLowerCase();
        List<Termini> rezultat = new ArrayList<>();
        for (Termini t : burimi) {
            if (statusi != null && t.getStatusi() != statusi) continue;
            if (!q.isEmpty()) {
                // Bashkojmë fushat ku lejohet kërkimi në një tekst të vetëm
                String tekst = (t.getKodiUnik() + " " + t.getPacienti().getEmriPlote() + " "
                        + t.getDentisti().getEmriPlote() + " " + t.getSherbimi().getEmri() + " "
                        + t.getShenimi()).toLowerCase();
                if (!tekst.contains(q)) continue;
            }
            rezultat.add(t);
        }
        return rezultat;
    }

    /** Totali në euro: shuma e çmimeve vetëm të termineve aktive (REZERVUAR) në listën e dhënë. */
    public double llogaritTotalinEuro(List<Termini> lista) {
        double totali = 0;
        if (lista == null) return totali;
        for (Termini t : lista) {
            if (t.eshteAktiv()) totali += t.getSherbimi().getCmimiEuro();
        }
        return totali;
    }

    /** Kontrollon nëse termini ekziston dhe i përket pacientit të dhënë (kontroll i pronësisë). */
    public boolean eshteTerminIPacientit(int terminiId, int pacientiId) {
        Termini t = gjejTermin(terminiId);
        return t != null && t.getPacienti().getId() == pacientiId;
    }

    /** Numri i termineve aktive (REZERVUAR). */
    public int numriTermineveAktive() {
        int numri = 0;
        for (Termini t : terminet) if (t.eshteAktiv()) numri++;
        return numri;
    }

    /**
     * Kthen orët e lira (çdo 15 minuta) për një dentist në një datë, për shërbimin e dhënë.
     * Përdor të njëjtin kontroll si rezervimi, prandaj rezultati përputhet gjithmonë me rregullat.
     * Kontrollon vetëm dentistin (pacienti nuk dihet ende), prandaj përdor një pacient pacientiProve.
     */
    public List<LocalTime> oraTeLira(Dentisti dentisti, Sherbimi sherbimi, LocalDate data) {
        List<LocalTime> lira = new ArrayList<>();
        if (dentisti == null || sherbimi == null || data == null) return lira;
        // Për të gjetur orët e lira përdorim një pacient prove (ID 0) që nuk ka termine; kontrollohet vetëm dentisti
        Pacienti pacientiProve = new Pacienti(0, "Prove", "Prove", "00000000", "");
        LocalTime ora = dentisti.getNderrimi().getFillimi();
        while (ora.isBefore(dentisti.getNderrimi().getMbarimi())) {
            if (kontrolloRregullat(pacientiProve, dentisti, sherbimi, data, ora, MenyraRezervimit.NE_KLINIKE, null) == null) {
                lira.add(ora);
            }
            ora = ora.plusMinutes(15);
        }
        return lira;
    }

    /** Dita e parë e punës (E hënë-E shtunë) që nga data e dhënë, përfshirë atë. */
    // Ndihmëse statike: kalon mbi të dielën për të gjetur ditën e parë të punës
    public static LocalDate ditaEPareEPunes(LocalDate nga) {
        LocalDate d = nga;
        while (d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
        return d;
    }
}
