import java.util.ArrayList;
import java.util.List;

/**
 * Klasa MenaxheriPerdoruesve: menaxhon llogaritë e përdoruesve: REGJISTRIMIN dhe KYÇJEN (Login).
 * Rregullat: fusha të detyrueshme, username unik (pa dallim shkronjash), fjalëkalim minimumi 8 karaktere.
 * Kur regjistrohet një pacient i ri, krijohet automatikisht edhe objekti Pacienti
 * te {@link MenaxheriTermineve}, që pacienti të mund të rezervojë termine.
 */
public class MenaxheriPerdoruesve {
    // Lista e të gjitha llogarive (në memorie)
    private final List<Perdoruesi> perdoruesit = new ArrayList<>();
    // Lidhja me menaxherin e termineve: që regjistrimi i pacientit ta shtojë edhe aty
    private final MenaxheriTermineve menaxheriTermineve;
    private int idRradhes = 1;

    // Konstruktori merr menaxherin e termineve (varësia që na duhet)
    public MenaxheriPerdoruesve(MenaxheriTermineve menaxheriTermineve) {
        this.menaxheriTermineve = menaxheriTermineve;
    }

    /** Llogari demo: recepsioni / klinika123 (recepsionist) dhe edonis / pacienti123 (pacient). */
    public void ngarkoLlogaritDemo() {
        // Email-et e llogarive demo janë @test.com; kyçja mund të bëhet me username OSE me email
        regjistroRecepsionist("Recepsioni i Klinikës", "recepsioni", "klinika123", "recepsioni@test.com");
        regjistro("Edonis", "Rabushaj", "044 100 200", "edonis@test.com", "edonis", "pacienti123");
    }

    public int numriPerdoruesve() { return perdoruesit.size(); }

    // Ndihmëse: gjen llogarinë sipas username-it, pa dallim shkronjash të mëdha/të vogla
    private Perdoruesi gjejSipasUsername(String username) {
        if (username == null) return null;
        for (Perdoruesi p : perdoruesit) {
            if (p.getUsername().equalsIgnoreCase(username.trim())) return p;   // username nuk dallon shkronjat e mëdha/të vogla
        }
        return null;
    }

    // Ndihmëse: kërkon llogarinë sipas username-it OSE sipas email-it (të dyja pa dallim shkronjash).
    // Së pari kontrollohet username-i (është gjithmonë unik); pastaj email-i, vetëm nëse nuk është bosh.
    private Perdoruesi gjejSipasUsernameOseEmail(String teksti) {
        Perdoruesi sipasUsername = gjejSipasUsername(teksti);
        if (sipasUsername != null || teksti == null) return sipasUsername;
        String t = teksti.trim();
        if (t.isEmpty()) return null;
        for (Perdoruesi p : perdoruesit) {
            if (!p.getEmail().isEmpty() && p.getEmail().equalsIgnoreCase(t)) return p;
        }
        return null;
    }

    // Ndihmëse: kontrollon nëse një email përdoret tashmë nga një llogari tjetër (pa dallim shkronjash)
    private boolean emailIZene(String email) {
        if (email == null || email.trim().isEmpty()) return false;
        for (Perdoruesi p : perdoruesit) {
            if (!p.getEmail().isEmpty() && p.getEmail().equalsIgnoreCase(email.trim())) return true;
        }
        return false;
    }

    // Llogaria e recepsionistit krijohet nga administrata (nuk ka vetëregjistrim për këtë rol).
    /** Regjistron një llogari recepsionisti (krijohet nga administrata e klinikës). */
    public RezultatiAutentikimit regjistroRecepsionist(String emriPlote, String username,
                                                       String fjalekalimi, String email) {
        try {
            Perdoruesi tentative = new Perdoruesi(idRradhes, emriPlote, username, fjalekalimi,
                    email, RoliPerdoruesit.RECEPSIONIST, null);   // validon të dhënat
            if (gjejSipasUsername(tentative.getUsername()) != null) {
                return RezultatiAutentikimit.deshtim("Username \"" + tentative.getUsername() + "\" është i zënë.");
            }
            if (emailIZene(tentative.getEmail())) {
                return RezultatiAutentikimit.deshtim("Email-i \"" + tentative.getEmail() + "\" është i zënë.");
            }
            perdoruesit.add(tentative);
            idRradhes++;
            return RezultatiAutentikimit.sukses("Llogaria e recepsionistit u krijua.", tentative);
        } catch (IllegalArgumentException e) {
            return RezultatiAutentikimit.deshtim(e.getMessage());
        }
    }

    /**
     * Regjistron një pacient të ri: krijon llogarinë dhe pacientin në sistemin e termineve.
     * Asgjë nuk ruhet nëse ndonjë e dhënë është e pavlefshme ose username është i zënë.
     */
    public RezultatiAutentikimit regjistro(String emri, String mbiemri, String telefoni, String email,
                                           String username, String fjalekalimi) {
        try {
            // 1) Validimi i të dhënave të llogarisë (fusha të detyrueshme, username >= 3, fjalëkalim >= 8);
            //    ende nuk ruhet asgjë, vetëm provojmë të krijojmë objektin
            String emriPlote = (emri == null ? "" : emri.trim()) + " " + (mbiemri == null ? "" : mbiemri.trim());
            Perdoruesi provaPerdoruesi = new Perdoruesi(idRradhes, emriPlote, username, fjalekalimi,
                    email, RoliPerdoruesit.PACIENT, null);
            // 2) username unik (nuk lejohen dy llogari me të njëjtin username)
            if (gjejSipasUsername(provaPerdoruesi.getUsername()) != null) {
                return RezultatiAutentikimit.deshtim("Username \"" + provaPerdoruesi.getUsername() + "\" është i zënë. Zgjidhni një tjetër.");
            }
            // 2b) email unik (nëse jepet): meqë kyçja lejohet edhe me email, dy llogari nuk duhet të kenë të njëjtin email
            if (emailIZene(provaPerdoruesi.getEmail())) {
                return RezultatiAutentikimit.deshtim("Email-i \"" + provaPerdoruesi.getEmail() + "\" është i zënë. Përdorni një tjetër.");
            }
            // 3) Krijimi i pacientit te MenaxheriTermineve (validon emrin, mbiemrin dhe telefonin;
            //    nëse janë të pavlefshëm hidhet përjashtim dhe nuk ruhet asgjë)
            Pacienti pacienti = menaxheriTermineve.shtoPacient(emri, mbiemri, telefoni, email);
            // 4) Llogaria lidhet me pacientin përmes ID-së; ruhet vetëm tani, kur gjithçka është e vlefshme
            Perdoruesi iRi = new Perdoruesi(idRradhes, pacienti.getEmriPlote(), username, fjalekalimi,
                    email, RoliPerdoruesit.PACIENT, pacienti.getId());
            perdoruesit.add(iRi);
            idRradhes++;
            return RezultatiAutentikimit.sukses("Regjistrimi u krye me sukses. Tani mund të kyçeni si \""
                    + iRi.getUsername() + "\".", iRi);
        } catch (IllegalArgumentException e) {
            return RezultatiAutentikimit.deshtim(e.getMessage());
        }
    }

    // Kyçja (Login): 1) fushat nuk mund të jenë bosh; 2) username duhet të ekzistojë; 3) fjalëkalimi duhet të përputhet.
    // Për siguri, mesazhi është i njëjtë për username të panjohur dhe fjalëkalim të gabuar.
    /**
     * Kyçja: kontrollon fushat dhe fjalëkalimin. Parametri {@code emailOseUsername} mund të jetë username-i
     * ose email-i i llogarisë (pa dallim shkronjash). Mesazhi është i njëjtë për të dyja gabimet (siguri).
     */
    public RezultatiAutentikimit kycu(String emailOseUsername, String fjalekalimi) {
        if (emailOseUsername == null || emailOseUsername.trim().isEmpty() || fjalekalimi == null || fjalekalimi.isEmpty()) {
            return RezultatiAutentikimit.deshtim("Username dhe fjalëkalimi janë të detyrueshëm.");
        }
        Perdoruesi p = gjejSipasUsernameOseEmail(emailOseUsername);
        if (p == null || !p.kontrolloFjalekalimin(fjalekalimi)) {
            return RezultatiAutentikimit.deshtim("Username ose fjalëkalim i pasaktë.");
        }
        return RezultatiAutentikimit.sukses("Mirësevini, " + p.getEmriPlote() + " (" + p.getRoli() + ").", p);
    }
}
