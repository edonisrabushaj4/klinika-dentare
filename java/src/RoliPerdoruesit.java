/**
 * ENUM: roli i përdoruesit në sistem. Roli përcakton çfarë veprimesh i lejohen pas kyçjes:
 *  - RECEPSIONIST = akses i plotë (të gjitha terminet, pacientët, testet);
 *  - PACIENT      = sheh dhe ndryshon vetëm terminet e veta.
 */
public enum RoliPerdoruesit {
    RECEPSIONIST("Recepsionist"),
    PACIENT("Pacient");

    // Teksti shqip që shfaqet në ekran
    private final String etiketa;

    RoliPerdoruesit(String etiketa) { this.etiketa = etiketa; }

    public String getEtiketa() { return etiketa; }

    @Override
    public String toString() { return etiketa; }
}
