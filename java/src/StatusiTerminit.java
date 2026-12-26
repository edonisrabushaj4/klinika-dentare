/**
 * ENUM që tregon gjendjen e një termini gjatë ciklit të tij të jetës:
 *  - REZERVUAR  = termini është aktiv dhe e zë orarin (vetëm ky status bllokon orarin);
 *  - ANULUAR    = termini u anulua, orari është i lirë përsëri;
 *  - PERFUNDUAR = pacienti e ka kryer vizitën;
 *  - FSHIRE     = termini u fshi; hiqet nga lista kryesore dhe ruhet te "Terminet e fshira".
 */
public enum StatusiTerminit {
    REZERVUAR("Rezervuar"),
    ANULUAR("Anuluar"),
    PERFUNDUAR("Përfunduar"),
    FSHIRE("I fshirë");

    // Teksti shqip që shfaqet në ekran
    private final String etiketa;

    StatusiTerminit(String etiketa) { this.etiketa = etiketa; }

    public String getEtiketa() { return etiketa; }

    @Override
    public String toString() { return etiketa; }
}
