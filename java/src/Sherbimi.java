/**
 * Klasa Sherbimi: një shërbim dentar (p.sh. pastrim, mbushje) me kohëzgjatje dhe çmim.
 * Kohëzgjatja është shumë e rëndësishme: nga ajo llogaritet ora e mbarimit të terminit
 * dhe kontrollohet nëse termini del jashtë ndërrimit ose mbivendoset me një tjetër.
 */
public class Sherbimi {
    // Identifikuesi unik i shërbimit
    private final int id;
    private String emri;
    // Sa minuta zgjat shërbimi (përdoret për të llogaritur orën e mbarimit)
    private int kohezgjatjaMinuta;
    // Çmimi në euro
    private double cmimiEuro;
    // Përshkrimi: çfarë përfshin trajtimi (shfaqet te çmimorja dhe te parapamja e rezervimit)
    private String pershkrimi;

    // Konstruktori i shkurtër (pa përshkrim): e ruajmë që kodi ekzistues të mos prishet.
    public Sherbimi(int id, String emri, int kohezgjatjaMinuta, double cmimiEuro) {
        this(id, emri, kohezgjatjaMinuta, cmimiEuro, "");
    }

    // Konstruktori i plotë: kontrollon emrin, kohëzgjatjen (> 0) dhe çmimin (jo negativ).
    public Sherbimi(int id, String emri, int kohezgjatjaMinuta, double cmimiEuro, String pershkrimi) {
        if (emri == null || emri.trim().isEmpty()) {
            throw new IllegalArgumentException("Emri i shërbimit është i detyrueshëm.");
        }
        if (kohezgjatjaMinuta <= 0) {
            throw new IllegalArgumentException("Kohëzgjatja e shërbimit duhet të jetë më e madhe se 0 minuta.");
        }
        if (cmimiEuro < 0) {
            throw new IllegalArgumentException("Çmimi nuk mund të jetë negativ.");
        }
        this.id = id;
        this.emri = emri.trim();
        this.kohezgjatjaMinuta = kohezgjatjaMinuta;
        this.cmimiEuro = cmimiEuro;
        this.pershkrimi = pershkrimi == null ? "" : pershkrimi.trim();
    }

    // Getter-at
    public int getId() { return id; }
    public String getEmri() { return emri; }
    public int getKohezgjatjaMinuta() { return kohezgjatjaMinuta; }
    public double getCmimiEuro() { return cmimiEuro; }
    public String getPershkrimi() { return pershkrimi; }

    // Kodi unik profesional i shërbimit: SHB-001, SHB-002, ... (ID-ja numerike mbetet e pandryshuar)
    public String getKodiUnik() { return String.format("SHB-%03d", id); }

    // Çmimi i formatuar me dy shifra pas presjes dhe simbolin e euros, p.sh. "35.00 €"
    public String getCmimiFormatuar() { return String.format(java.util.Locale.US, "%.2f €", cmimiEuro); }

    // toString(): teksti për shfaqje në menu.
    @Override
    public String toString() {
        return String.format(java.util.Locale.US, "Shërbimi %s: %s - %d min - %.2f €", getKodiUnik(), emri, kohezgjatjaMinuta, cmimiEuro);
    }
}
