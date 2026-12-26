/**
 * ENUM: mënyra se si është bërë rezervimi i terminit.
 *  - NE_KLINIKE = rezervim nga recepsionisti (në klinikë ose në telefon);
 *  - ONLINE     = rezervim që e bën vetë pacienti nga llogaria e tij.
 */
public enum MenyraRezervimit {
    NE_KLINIKE("Në klinikë"),
    ONLINE("Online");

    // Teksti shqip që shfaqet në ekran
    private final String etiketa;

    MenyraRezervimit(String etiketa) { this.etiketa = etiketa; }

    public String getEtiketa() { return etiketa; }

    @Override
    public String toString() { return etiketa; }
}
