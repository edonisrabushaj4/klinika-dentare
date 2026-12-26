import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Klasa KlinikaDentareApp: aplikacioni me menu në konsolë për modulin "Caktimi i termineve".
 * Rrjedha: 1) menuja e hyrjes (Kyçu / Regjistrohu / Teste / Dil);
 *          2) pas kyçjes, menuja sipas rolit (recepsionist = të gjitha funksionet, pacient = terminet e veta).
 * KUJDES: kjo klasë merr vetëm hyrjen dhe daljen (Scanner dhe System.out). Nuk ka rregulla biznesi;
 * të gjitha rregullat janë në {@link MenaxheriTermineve} dhe {@link MenaxheriPerdoruesve}.
 * Ky është ndarja e përgjegjësive: menuja mund të zëvendësohet (p.sh. me ndërfaqe grafike) pa prekur rregullat.
 */
public class KlinikaDentareApp {
    // Formatet e datës dhe orës që pranon programi: dd.MM.vvvv (p.sh. 14.12.2026) dhe HH:mm (p.sh. 09:30).
    // STRICT = nuk pranon data që nuk ekzistojnë (p.sh. 31.02.2026).
    private static final DateTimeFormatter DATA_HYRJE =
            DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter ORA_HYRJE = DateTimeFormatter.ofPattern("H:mm");

    // Dy menaxherët: njëri për terminet, tjetri për llogaritë (kyçje/regjistrim)
    private final MenaxheriTermineve menaxheri = new MenaxheriTermineve();
    private final MenaxheriPerdoruesve perdoruesit = new MenaxheriPerdoruesve(menaxheri);
    // Përdoruesi i kyçur aktualisht; null = askush nuk është kyçur
    private Perdoruesi perdoruesiAktual = null;   // null = askush nuk është kyçur
    // Bëhet true kur përdoruesi zgjedh "0. Dil nga programi" nga menuja e rolit
    private boolean dilNgaProgrami = false;
    // Scanner lexon nga tastiera (System.in) me kodim UTF-8, që shkronjat ë dhe ç të lexohen saktë
    private final Scanner skaneri = new Scanner(System.in, "UTF-8");

    // Pika e nisjes së programit: krijon aplikacionin, ngarkon të dhënat shembull dhe llogaritë demo, pastaj nis menunë.
    public static void main(String[] args) {
        KlinikaDentareApp app = new KlinikaDentareApp();
        app.menaxheri.ngarkoTeDhenaShembull();
        app.menaxheri.ngarkoTermineShembull();
        app.perdoruesit.ngarkoLlogaritDemo();
        app.nise();
    }

    // Cikli kryesor: shfaq menunë e hyrjes dhe ekzekuton zgjedhjen derisa përdoruesi të dalë.
    private void nise() {
        System.out.println("=== KLINIKA DENTARE - Caktimi i termineve ===");
        try {
            boolean vazhdo = true;
            while (vazhdo) {
                shfaqMenuneAutentikimit();
                String zgjedhja = lexo("Zgjedhja juaj: ");
                switch (zgjedhja) {
                    case "1":
                        kycu();
                        if (perdoruesiAktual != null) {
                            if (perdoruesiAktual.getRoli() == RoliPerdoruesit.RECEPSIONIST) {
                                menuRecepsionisti();
                            } else {
                                menuPacienti();
                            }
                            perdoruesiAktual = null;   // pas daljes nga menuja = çkyçje
                            if (dilNgaProgrami) vazhdo = false;
                        }
                        break;
                    case "2": regjistrohu(); break;
                    case "3": TestKlinikaDentare.ekzekuto(); break;
                    case "0": vazhdo = false; break;
                    default: System.out.println("Zgjedhje e pavlefshme. Provoni përsëri.");
                }
            }
        } catch (NoSuchElementException e) {
            System.out.println("\n(Hyrja përfundoi.)");
        }
        System.out.println("Faleminderit! Programi u mbyll.");
    }

    // Shfaq menunë e hyrjes në sistem
    private void shfaqMenuneAutentikimit() {
        System.out.println();
        System.out.println("------------- HYRJA NË SISTEM -------------");
        System.out.println(" 1. Kyçu (Login)");
        System.out.println(" 2. Regjistrohu (Register)");
        System.out.println(" 3. Ekzekuto testet automatike");
        System.out.println(" 0. Dil");
        System.out.println("-------------------------------------------");
        System.out.println(" (Llogari demo: recepsioni / klinika123  ose  edonis / pacienti123)");
    }

    // ---------------------- Kyçja dhe regjistrimi ----------------------

    // Kyçja (Login): lexon username dhe fjalëkalimin dhe e thërret MenaxheriPerdoruesve.kycu(...).
    // Nëse suksesi, ruhet përdoruesi i kyçur.
    private void kycu() {
        String username = lexo("Username: ");
        String fjalekalimi = lexo("Fjalëkalimi: ");
        RezultatiAutentikimit r = perdoruesit.kycu(username, fjalekalimi);
        System.out.println(r);
        if (r.isSukses()) {
            perdoruesiAktual = r.getPerdoruesi();
        }
    }

    // Regjistrimi (Register): lexon të dhënat e pacientit të ri dhe e thërret MenaxheriPerdoruesve.regjistro(...).
    private void regjistrohu() {
        System.out.println("--- Regjistrim i pacientit të ri ---");
        String emri = lexo("Emri: ");
        String mbiemri = lexo("Mbiemri: ");
        String telefoni = lexo("Telefoni: ");
        String email = lexo("Email (opsional): ");
        String username = lexo("Username (min. " + Perdoruesi.GJATESIA_MINIMALE_USERNAME + " karaktere): ");
        String fjalekalimi = lexo("Fjalëkalimi (min. " + Perdoruesi.GJATESIA_MINIMALE_FJALEKALIMIT + " karaktere): ");
        System.out.println(perdoruesit.regjistro(emri, mbiemri, telefoni, email, username, fjalekalimi));
    }

    // ---------------------- Menuja e recepsionistit (të gjitha funksionet) ----------------------

    // Menuja e recepsionistit: akses i plotë. Çdo zgjedhje thërret një metodë më poshtë.
    private void menuRecepsionisti() {
        boolean vazhdo = true;
        while (vazhdo) {
            shfaqMenuneRecepsionistit();
            String zgjedhja = lexo("Zgjedhja juaj: ");
            switch (zgjedhja) {
                case "1": shfaqDentistet(); break;
                case "2": shfaqSherbimet(); break;
                case "3": shfaqPacientet(); break;
                case "4": rezervoTermin(); break;
                case "5": shfaqTerminet(menaxheri.listoTeGjitha()); break;
                case "6": terminetSipasDentistit(); break;
                case "7": terminetSipasDates(); break;
                case "8": shfaqOraTeLira(); break;
                case "9": anuloTermin(); break;
                case "10": zhvendosTermin(); break;
                case "11": TestKlinikaDentare.ekzekuto(); break;
                case "13": fshiTermin(); break;
                case "14": shfaqTerminetEFshira(); break;
                case "15": kerkoTermine(); break;
                case "12": vazhdo = false; System.out.println("U çkyçët."); break;
                case "0": vazhdo = false; dilNgaProgrami = true; break;
                default: System.out.println("Zgjedhje e pavlefshme. Provoni përsëri.");
            }
        }
    }

    private void shfaqMenuneRecepsionistit() {
        System.out.println();
        System.out.println("-------- MENUJA E RECEPSIONISTIT (" + perdoruesiAktual.getEmriPlote() + ") --------");
        System.out.println(" 1. Shfaq dentistët");
        System.out.println(" 2. Shfaq shërbimet");
        System.out.println(" 3. Shfaq pacientët");
        System.out.println(" 4. Rezervo termin të ri");
        System.out.println(" 5. Shfaq të gjitha terminet");
        System.out.println(" 6. Shfaq terminet sipas dentistit");
        System.out.println(" 7. Shfaq terminet sipas datës");
        System.out.println(" 8. Shfaq oraret e lira të një dentisti");
        System.out.println(" 9. Anulo termin");
        System.out.println("10. Zhvendos termin");
        System.out.println("11. Ekzekuto testet automatike");
        System.out.println("13. Fshi termin");
        System.out.println("14. Shiko terminet e fshira");
        System.out.println("15. Kërko / filtro termine (kodi unik, emri, statusi)");
        System.out.println("12. Çkyçu (kthehu te hyrja)");
        System.out.println(" 0. Dil nga programi");
        System.out.println("----------------------------------------");
    }

    // ---------------------- Menuja e pacientit (vetëm terminet e tij) ----------------------

    // Menuja e pacientit: i kufizuar; sheh dhe ndryshon vetëm terminet e veta.
    private void menuPacienti() {
        boolean vazhdo = true;
        while (vazhdo) {
            System.out.println();
            System.out.println("-------- MENUJA E PACIENTIT (" + perdoruesiAktual.getEmriPlote() + ") --------");
            System.out.println(" 1. Shfaq dentistët");
            System.out.println(" 2. Shfaq shërbimet");
            System.out.println(" 3. Shfaq oraret e lira të një dentisti");
            System.out.println(" 4. Rezervo termin (online)");
            System.out.println(" 5. Terminet e mia");
            System.out.println(" 6. Anulo terminin tim");
            System.out.println(" 7. Zhvendos terminin tim");
            System.out.println(" 9. Fshi terminin tim");
            System.out.println("10. Shiko terminet e mia të fshira");
            System.out.println("11. Kërko / filtro terminet e mia");
            System.out.println(" 8. Çkyçu (kthehu te hyrja)");
            System.out.println(" 0. Dil nga programi");
            System.out.println("----------------------------------------");
            String zgjedhja = lexo("Zgjedhja juaj: ");
            switch (zgjedhja) {
                case "1": shfaqDentistet(); break;
                case "2": shfaqSherbimet(); break;
                case "3": shfaqOraTeLira(); break;
                case "4": rezervoTermin(); break;
                case "5": shfaqTerminet(menaxheri.listoSipasPacientit(perdoruesiAktual.getPacientiId())); break;
                case "6": anuloTermin(); break;
                case "7": zhvendosTermin(); break;
                case "9": fshiTermin(); break;
                case "10": shfaqTerminetEFshira(); break;
                case "11": kerkoTermine(); break;
                case "8": vazhdo = false; System.out.println("U çkyçët."); break;
                case "0": vazhdo = false; dilNgaProgrami = true; break;
                default: System.out.println("Zgjedhje e pavlefshme. Provoni përsëri.");
            }
        }
    }

    // A është përdoruesi i kyçur pacient? (përdoret për të kufizuar veprimet)
    private boolean eshtePacient() {
        return perdoruesiAktual != null && perdoruesiAktual.getRoli() == RoliPerdoruesit.PACIENT;
    }

    // ---------------------- Shfaqje ----------------------

    // Metodat shfaq...: thjesht printojnë listat (të gjitha përdorin toString() të klasave)
    private void shfaqDentistet() {
        for (Dentisti d : menaxheri.getDentistet()) System.out.println(d);
    }

    // Çmimorja: kodi, emri, kohëzgjatja, çmimi dhe çfarë përfshin trajtimi
    private void shfaqSherbimet() {
        System.out.println("--- Çmimorja e shërbimeve ---");
        for (Sherbimi s : menaxheri.getSherbimet()) {
            System.out.println(s + " (ID " + s.getId() + ")");
            if (!s.getPershkrimi().isEmpty()) System.out.println("      Çfarë përfshin: " + s.getPershkrimi());
        }
    }

    private void shfaqPacientet() {
        for (Pacienti p : menaxheri.getPacientet()) System.out.println(p);
    }

    private void shfaqTerminet(List<Termini> lista) {
        if (lista.isEmpty()) {
            System.out.println("Nuk ka termine për t'u shfaqur.");
            return;
        }
        for (Termini t : lista) System.out.println(t);
        // Totali në euro llogaritet vetëm për terminet aktive (REZERVUAR)
        System.out.printf(java.util.Locale.US, "Totali (termine aktive): %.2f €%n", menaxheri.llogaritTotalinEuro(lista));
    }

    // Listimi i termineve sipas dentistit dhe sipas datës
    private void terminetSipasDentistit() {
        shfaqDentistet();
        Integer id = lexoInt("ID e dentistit: ");
        if (id == null) return;
        if (menaxheri.gjejDentist(id) == null) {
            System.out.println("Dentisti me ID " + id + " nuk ekziston.");
            return;
        }
        shfaqTerminet(menaxheri.listoSipasDentistit(id));
    }

    private void terminetSipasDates() {
        LocalDate data = lexoDaten("Data (dd.MM.vvvv, p.sh. 15.12.2026): ");
        if (data == null) return;
        shfaqTerminet(menaxheri.listoSipasDates(data));
    }

    // Shfaq orët e lira të një dentisti për një shërbim dhe datë (nga MenaxheriTermineve.oraTeLira)
    private void shfaqOraTeLira() {
        shfaqDentistet();
        Integer dId = lexoInt("ID e dentistit: ");
        if (dId == null) return;
        shfaqSherbimet();
        Integer sId = lexoInt("ID e shërbimit: ");
        if (sId == null) return;
        LocalDate data = lexoDaten("Data (dd.MM.vvvv): ");
        if (data == null) return;
        Dentisti d = menaxheri.gjejDentist(dId);
        Sherbimi s = menaxheri.gjejSherbim(sId);
        if (d == null || s == null) {
            System.out.println("Dentisti ose shërbimi nuk ekziston.");
            return;
        }
        List<LocalTime> lira = menaxheri.oraTeLira(d, s, data);
        if (lira.isEmpty()) {
            System.out.println("Nuk ka orë të lira për këtë dentist në këtë datë.");
        } else {
            System.out.println("Orët e lira (fillimi i terminit): " + lira);
        }
    }

    // ---------------------- Veprime ----------------------

    // Rezervimi: lexon të dhënat dhe i dërgon te MenaxheriTermineve.rezervo(...). Rregullat nuk kontrollohen këtu.
    // Pacienti i kyçur rezervon vetëm për veten dhe gjithmonë ONLINE; recepsionisti zgjedh pacientin dhe mënyrën.
    private void rezervoTermin() {
        Pacienti pacienti = null;
        String emri = null, mbiemri = null, telefoni = null, email = null;
        Integer pId;
        if (eshtePacient()) {
            pId = perdoruesiAktual.getPacientiId();   // pacienti rezervon vetëm për veten
        } else {
            shfaqPacientet();
            pId = lexoInt("ID e pacientit ekzistues (0 = pacient i ri): ");
            if (pId == null) return;
        }
        if (pId == 0) {
            emri = lexo("Emri: ");
            mbiemri = lexo("Mbiemri: ");
            telefoni = lexo("Telefoni: ");
            email = lexo("Email (opsional): ");
        } else {
            pacienti = menaxheri.gjejPacient(pId);
            if (pacienti == null) {
                System.out.println("Pacienti me ID " + pId + " nuk ekziston.");
                return;
            }
        }
        shfaqDentistet();
        Integer dId = lexoInt("ID e dentistit: ");
        if (dId == null) return;
        shfaqSherbimet();
        Integer sId = lexoInt("ID e shërbimit: ");
        if (sId == null) return;
        LocalDate data = lexoDaten("Data (dd.MM.vvvv): ");
        if (data == null) return;
        LocalTime ora = lexoOren("Ora e fillimit (HH:mm): ");
        if (ora == null) return;
        MenyraRezervimit menyra;
        if (eshtePacient()) {
            menyra = MenyraRezervimit.ONLINE;   // rezervimi nga pacienti është gjithmonë online
        } else {
            Integer m = lexoInt("Mënyra: 1 = Në klinikë, 2 = Online: ");
            if (m == null) return;
            menyra = (m == 2) ? MenyraRezervimit.ONLINE : MenyraRezervimit.NE_KLINIKE;
        }

        // Shënimi është opsional: nëse shtypet vetëm Enter, mbetet bosh
        String shenimi = lexo("Çfarë duhet rregulluar / Shënim (opsionale, Enter për ta kapërcyer): ");

        Dentisti dentisti = menaxheri.gjejDentist(dId);
        Sherbimi sherbimi = menaxheri.gjejSherbim(sId);
        if (sherbimi != null) {
            // Parapamje e çmimit para se të përfundojë rezervimi
            System.out.println("Çmimi: " + sherbimi.getCmimiFormatuar() + " | Kohëzgjatja: " + sherbimi.getKohezgjatjaMinuta()
                    + " min | Përfshin: " + sherbimi.getPershkrimi());
        }
        RezultatiVeprimit r;
        if (pacienti != null) {
            r = menaxheri.rezervo(pacienti, dentisti, sherbimi, data, ora, menyra, shenimi);
        } else {
            r = menaxheri.rezervoMePacientTeRi(emri, mbiemri, telefoni, email, dentisti, sherbimi, data, ora, menyra, shenimi);
        }
        System.out.println(r);
    }

    // Anulimi dhe zhvendosja: pacienti mund të ndryshojë vetëm terminet e veta (kontroll pronësie).
    private void anuloTermin() {
        shfaqTerminet(listaPerPerdoruesin());
        Integer id = lexoInt("ID e terminit që anulohet: ");
        if (id == null || !lejohetTerminin(id)) return;
        System.out.println(menaxheri.anuloTerminin(id));
    }

    // Fshirja: heq terminin nga lista kryesore dhe e ruan te "Terminet e fshira".
    // Pacienti mund të fshijë vetëm terminet e veta (i njëjti kontroll pronësie si te anulimi).
    private void fshiTermin() {
        shfaqTerminet(listaPerPerdoruesin());
        Integer id = lexoInt("ID e terminit që fshihet: ");
        if (id == null || !lejohetTerminin(id)) return;
        System.out.println(menaxheri.fshiTerminin(id));
    }

    // Shfaq terminet e fshira: recepsionisti i sheh të gjitha, pacienti vetëm të vetat.
    private void shfaqTerminetEFshira() {
        List<Termini> fshira = eshtePacient()
                ? menaxheri.getTerminetEFshiraPerPacient(perdoruesiAktual.getPacientiId())
                : menaxheri.getTerminetEFshira();
        System.out.println("--- Terminet e fshira ---");
        if (fshira.isEmpty()) {
            System.out.println("Nuk ka termine të fshira.");
            return;
        }
        for (Termini t : fshira) System.out.println(t);
    }

    // Kërkimi dhe filtrimi: sipas kodit unik, emrit të pacientit/dentistit/shërbimit dhe statusit.
    // Pacienti kërkon vetëm brenda termineve të veta.
    private void kerkoTermine() {
        String fjala = lexo("Kërko (kodi TRM-..., pacienti, dentisti, shërbimi; Enter = të gjitha): ");
        String st = lexo("Statusi: 1 = I rezervuar, 2 = I anuluar, Enter = të gjitha: ");
        StatusiTerminit statusi = st.equals("1") ? StatusiTerminit.REZERVUAR
                : st.equals("2") ? StatusiTerminit.ANULUAR : null;
        List<Termini> burimi = listaPerPerdoruesin();
        shfaqTerminet(menaxheri.kerkoNeListe(burimi, fjala, statusi));
    }

    private void zhvendosTermin() {
        shfaqTerminet(listaPerPerdoruesin());
        Integer id = lexoInt("ID e terminit që zhvendoset: ");
        if (id == null || !lejohetTerminin(id)) return;
        LocalDate data = lexoDaten("Data e re (dd.MM.vvvv): ");
        if (data == null) return;
        LocalTime ora = lexoOren("Ora e re (HH:mm): ");
        if (ora == null) return;
        System.out.println(menaxheri.zhvendosTerminin(id, data, ora));
    }

    // Ndihmësit për hyrjen: lexojnë tekst, numër, datë dhe orë dhe trajtojnë gabimet e formatit pa u prishur programi.
    /** Recepsionisti shikon të gjitha terminet; pacienti vetëm të tijat. */
    private List<Termini> listaPerPerdoruesin() {
        if (eshtePacient()) return menaxheri.listoSipasPacientit(perdoruesiAktual.getPacientiId());
        return menaxheri.listoTeGjitha();
    }

    /** Pacienti mund të ndryshojë vetëm terminet e veta. */
    private boolean lejohetTerminin(int terminiId) {
        if (eshtePacient() && !menaxheri.eshteTerminIPacientit(terminiId, perdoruesiAktual.getPacientiId())) {
            System.out.println("[REFUZUAR] Mund të ndryshoni vetëm terminet tuaja.");
            return false;
        }
        return true;
    }

    // ---------------------- Ndihmës për hyrjen ----------------------

    private String lexo(String mesazhi) {
        System.out.print(mesazhi);
        String rreshti = skaneri.nextLine();   // hedh NoSuchElementException kur mbaron hyrja
        System.out.println();
        return rreshti.trim();
    }

    private Integer lexoInt(String mesazhi) {
        String tekst = lexo(mesazhi);
        try {
            return Integer.parseInt(tekst);
        } catch (NumberFormatException e) {
            System.out.println("Vlerë e pavlefshme: duhet numër i plotë.");
            return null;
        }
    }

    private LocalDate lexoDaten(String mesazhi) {
        String tekst = lexo(mesazhi);
        try {
            return LocalDate.parse(tekst, DATA_HYRJE);
        } catch (DateTimeParseException e) {
            System.out.println("Data nuk është valide. Formati i pritur: dd.MM.vvvv (p.sh. 15.12.2026).");
            return null;
        }
    }

    private LocalTime lexoOren(String mesazhi) {
        String tekst = lexo(mesazhi);
        try {
            return LocalTime.parse(tekst, ORA_HYRJE);
        } catch (DateTimeParseException e) {
            System.out.println("Ora nuk është valide. Formati i pritur: HH:mm (p.sh. 09:30).");
            return null;
        }
    }
}
