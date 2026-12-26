/**
 * Klasa Pacienti: përfaqëson një pacient të klinikës.
 * Të dhënat e detyrueshme janë emri, mbiemri dhe telefoni; email-i është opsional.
 * ENKAPSULIM: fushat janë private, kështu që nuk mund të vendoset një vlerë e gabuar
 * nga jashtë; çdo ndryshim kalon nga setter-at, që bëjnë validimin.
 */
public class Pacienti {
    // Identifikuesi unik i pacientit (nuk ndryshon kurrë, prandaj është final)
    private final int id;
    // Të dhënat personale të pacientit
    private String emri;
    private String mbiemri;
    private String telefoni;
    private String email;

    // Konstruktori: krijon pacientin dhe i validon të dhënat përmes setter-ave.
    // Nëse një e dhënë është e pavlefshme, hidhet IllegalArgumentException dhe objekti nuk krijohet.
    public Pacienti(int id, String emri, String mbiemri, String telefoni, String email) {
        this.id = id;
        setEmri(emri);
        setMbiemri(mbiemri);
        setTelefoni(telefoni);
        setEmail(email);
    }

    // Getter-at: mundësojnë leximin e fushave private.
    public int getId() { return id; }
    public String getEmri() { return emri; }
    public String getMbiemri() { return mbiemri; }
    public String getTelefoni() { return telefoni; }
    public String getEmail() { return email; }

    // Kodi unik profesional i pacientit: PAC-001, PAC-002, ... (ID-ja numerike mbetet e pandryshuar)
    public String getKodiUnik() { return String.format("PAC-%03d", id); }

    // Emri dhe mbiemri së bashku, p.sh. "Besa Hoti"
    public String getEmriPlote() { return emri + " " + mbiemri; }

    // Setter-at me validim: refuzojnë vlerat bosh ose të pavlefshme.
    public final void setEmri(String emri) {
        if (emri == null || emri.trim().isEmpty()) {
            throw new IllegalArgumentException("Emri i pacientit është i detyrueshëm.");
        }
        this.emri = emri.trim();
    }

    public final void setMbiemri(String mbiemri) {
        if (mbiemri == null || mbiemri.trim().isEmpty()) {
            throw new IllegalArgumentException("Mbiemri i pacientit është i detyrueshëm.");
        }
        this.mbiemri = mbiemri.trim();
    }

    // Telefoni: i detyrueshëm; lejohen vetëm shifra, hapësira, + dhe -; duhen të paktën 8 shifra.
    public final void setTelefoni(String telefoni) {
        if (telefoni == null || telefoni.trim().isEmpty()) {
            throw new IllegalArgumentException("Numri i telefonit të pacientit është i detyrueshëm.");
        }
        String pastruar = telefoni.trim();
        // lejojmë shifra, hapësira, '+' dhe '-', por duhen të paktën 8 shifra
        if (!pastruar.matches("[0-9+\\- ]+") || pastruar.replaceAll("[^0-9]", "").length() < 8) {
            throw new IllegalArgumentException("Numri i telefonit nuk është valid (duhen të paktën 8 shifra).");
        }
        this.telefoni = pastruar;
    }

    // Email-i është opsional: nëse jepet, duhet të përmbajë shenjën @.
    public final void setEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            this.email = "";   // email-i është opsional
            return;
        }
        if (!email.contains("@")) {
            throw new IllegalArgumentException("Email-i nuk është valid.");
        }
        this.email = email.trim();
    }

    // toString(): teksti që shfaqet kur printojmë pacientin në menu.
    @Override
    public String toString() {
        String pjesaEmail = email.isEmpty() ? "" : ", " + email;
        return "Pacienti " + getKodiUnik() + ": " + getEmriPlote() + " (" + telefoni + pjesaEmail + ")";
    }
}
