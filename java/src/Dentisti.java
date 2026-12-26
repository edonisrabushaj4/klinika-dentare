/**
 * Klasa Dentisti: përfaqëson një dentist të klinikës, me specializimin dhe ndërrimin e tij.
 * Ndërrimi (paradite ose pasdite) përcakton se kur mund të ketë termine dentisti.
 * Fushat janë private (enkapsulim); validimi bëhet në konstruktor dhe te setNderrimi.
 */
public class Dentisti {
    // Identifikuesi unik i dentistit
    private final int id;
    private String emri;
    private String mbiemri;
    private String specializimi;
    // Ndërrimi i punës: lidhja me enum-in Nderrimi (kompozim: dentisti "ka një" ndërrim)
    private Nderrimi nderrimi;

    // Konstruktori: kontrollon që emri, mbiemri dhe ndërrimi të mos mungojnë.
    public Dentisti(int id, String emri, String mbiemri, String specializimi, Nderrimi nderrimi) {
        if (emri == null || emri.trim().isEmpty() || mbiemri == null || mbiemri.trim().isEmpty()) {
            throw new IllegalArgumentException("Emri dhe mbiemri i dentistit janë të detyrueshëm.");
        }
        if (nderrimi == null) {
            throw new IllegalArgumentException("Ndërrimi i dentistit është i detyrueshëm.");
        }
        this.id = id;
        this.emri = emri.trim();
        this.mbiemri = mbiemri.trim();
        this.specializimi = specializimi == null ? "" : specializimi.trim();
        this.nderrimi = nderrimi;
    }

    // Getter-at
    public int getId() { return id; }
    public String getEmri() { return emri; }
    public String getMbiemri() { return mbiemri; }
    public String getSpecializimi() { return specializimi; }
    public Nderrimi getNderrimi() { return nderrimi; }

    // Kodi unik profesional i dentistit: DNT-001, DNT-002, ... (ID-ja numerike mbetet e pandryshuar)
    public String getKodiUnik() { return String.format("DNT-%03d", id); }

    // Emri me titull, p.sh. "Dr. Arben Krasniqi"
    public String getEmriPlote() { return "Dr. " + emri + " " + mbiemri; }

    // Ndërrimi mund të ndryshohet, por jo të vendoset bosh (null).
    public void setNderrimi(Nderrimi nderrimi) {
        if (nderrimi == null) {
            throw new IllegalArgumentException("Ndërrimi i dentistit është i detyrueshëm.");
        }
        this.nderrimi = nderrimi;
    }

    // toString(): teksti për shfaqje në menu.
    @Override
    public String toString() {
        return "Dentisti " + getKodiUnik() + ": " + getEmriPlote() + " - " + specializimi + " - " + nderrimi;
    }
}
