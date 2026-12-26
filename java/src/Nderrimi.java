import java.time.LocalTime;

/**
 * ENUM = lloj i veçantë i Java-s që ka një numër të fiksuar vlerash.
 * Këtu përfaqëson ndërrimin e punës së dentistit. Klinika punon me dy ndërrime:
 * paradite (08:00-14:00) dhe pasdite (14:00-20:00).
 * Çdo vlerë e enum-it mban emrin, orën e fillimit dhe orën e mbarimit të ndërrimit,
 * kështu që orari është në një vend të vetëm dhe nuk përsëritet nëpër kod.
 */
public enum Nderrimi {
    PARADITE("Paradite", LocalTime.of(8, 0), LocalTime.of(14, 0)),
    PASDITE("Pasdite", LocalTime.of(14, 0), LocalTime.of(20, 0));

    // Emri që shfaqet në ekran (p.sh. "Paradite")
    private final String emri;
    // Ora kur fillon ndërrimi (p.sh. 08:00)
    private final LocalTime fillimi;
    // Ora kur mbaron ndërrimi (p.sh. 14:00)
    private final LocalTime mbarimi;

    // Konstruktori i enum-it: thirret automatikisht për PARADITE dhe PASDITE.
    Nderrimi(String emri, LocalTime fillimi, LocalTime mbarimi) {
        this.emri = emri;
        this.fillimi = fillimi;
        this.mbarimi = mbarimi;
    }

    // Getter-at: lexojmë fushat private nga jashtë klasës (enkapsulim).
    public String getEmri() { return emri; }
    public LocalTime getFillimi() { return fillimi; }
    public LocalTime getMbarimi() { return mbarimi; }

    /**
     * Kontrollon nëse intervali [fillimi, mbarimi] është tërësisht brenda ndërrimit.
     * Ora e mbarimit mund të jetë sa fundi i ndërrimit (p.sh. 13:30 + 30 min = 14:00 lejohet),
     * por jo më vonë.
     */
    public boolean pranon(LocalTime oraFillimit, LocalTime oraMbarimit) {
        // Rregulli: termini nuk mund të fillojë para fillimit të ndërrimit...
        boolean fillimiNeRregull = !oraFillimit.isBefore(fillimi);
        // ...dhe nuk mund të mbarojë pas fundit të ndërrimit (mbarimi saktë në fund lejohet).
        boolean mbarimiNeRregull = !oraMbarimit.isAfter(mbarimi);
        // Termini pranohet vetëm kur të dy kushtet plotësohen.
        return fillimiNeRregull && mbarimiNeRregull;
    }

    // toString(): si shfaqet ndërrimi në ekran, p.sh. "Paradite (08:00-14:00)".
    @Override
    public String toString() {
        return emri + " (" + fillimi + "-" + mbarimi + ")";
    }
}
