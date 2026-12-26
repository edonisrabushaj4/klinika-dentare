import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;

/**
 * Klasa Termini: një termin i rezervuar. Është klasa qendrore e modulit sepse lidh
 * pacientin, dentistin dhe shërbimin në një datë dhe orar (KOMPOZIM).
 * Ora e mbarimit llogaritet automatikisht: oraFillimit + kohëzgjatja e shërbimit.
 * Termini mban edhe statusin (Rezervuar / Anuluar / Përfunduar) dhe mënyrën e rezervimit.
 */
public class Termini {
    // Formati i datës që shfaqet kudo në program: dd.MM.yyyy (p.sh. 14.12.2026)
    public static final DateTimeFormatter FORMATI_DATES = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // Identifikuesi unik i terminit
    private final int id;
    // Kush, te kush dhe për çfarë shërbimi (lidhjet me klasat e tjera)
    private final Pacienti pacienti;
    private final Dentisti dentisti;
    private final Sherbimi sherbimi;
    // Kur zhvillohet termini: data, ora e fillimit dhe ora e mbarimit (e llogaritur)
    private LocalDate data;
    private LocalTime oraFillimit;
    private LocalTime oraMbarimit;
    // Si u rezervua (në klinikë / online) dhe në ç'gjendje është termini tani
    private final MenyraRezervimit menyraRezervimit;
    private StatusiTerminit statusi;
    // Kodi unik profesional i terminit, p.sh. TRM-2026-0001 (viti i krijimit + numri i terminit me 4 shifra)
    private final String kodiUnik;
    // Shënimi opsional i vizitës: çfarë duhet rregulluar (p.sh. "Dhimbje në dhëmballën e djathtë")
    private String shenimi;

    // Konstruktori pa shënim (e ruajmë që kodi ekzistues të mos prishet): shënimi është bosh.
    public Termini(int id, Pacienti pacienti, Dentisti dentisti, Sherbimi sherbimi,
                   LocalDate data, LocalTime oraFillimit, MenyraRezervimit menyraRezervimit) {
        this(id, pacienti, dentisti, sherbimi, data, oraFillimit, menyraRezervimit, "");
    }

    // Konstruktori i plotë: ora e mbarimit llogaritet këtu; çdo termin i ri fillon me status REZERVUAR.
    public Termini(int id, Pacienti pacienti, Dentisti dentisti, Sherbimi sherbimi,
                   LocalDate data, LocalTime oraFillimit, MenyraRezervimit menyraRezervimit, String shenimi) {
        this.id = id;
        this.pacienti = pacienti;
        this.dentisti = dentisti;
        this.sherbimi = sherbimi;
        this.data = data;
        this.oraFillimit = oraFillimit;
        this.oraMbarimit = oraFillimit.plusMinutes(sherbimi.getKohezgjatjaMinuta());
        this.menyraRezervimit = menyraRezervimit;
        this.statusi = StatusiTerminit.REZERVUAR;
        // Kodi gjenerohet një herë dhe nuk ndryshon më (as pas zhvendosjes): TRM-VITI-0001
        this.kodiUnik = String.format("TRM-%d-%04d", Year.now().getValue(), id);
        this.shenimi = shenimi == null ? "" : shenimi.trim();
    }

    // Getter-at
    public int getId() { return id; }
    public Pacienti getPacienti() { return pacienti; }
    public Dentisti getDentisti() { return dentisti; }
    public Sherbimi getSherbimi() { return sherbimi; }
    public LocalDate getData() { return data; }
    public LocalTime getOraFillimit() { return oraFillimit; }
    public LocalTime getOraMbarimit() { return oraMbarimit; }
    public MenyraRezervimit getMenyraRezervimit() { return menyraRezervimit; }
    public StatusiTerminit getStatusi() { return statusi; }
    public String getKodiUnik() { return kodiUnik; }
    public String getShenimi() { return shenimi; }
    // Çmimi i terminit është çmimi i shërbimit të zgjedhur
    public double getCmimiEuro() { return sherbimi.getCmimiEuro(); }

    /** Termini është aktiv vetëm kur është REZERVUAR (vetëm ai zë orar). */
    public boolean eshteAktiv() { return statusi == StatusiTerminit.REZERVUAR; }

    // Ndryshimet e statusit: anulimi dhe shënimi si i përfunduar.
    public void anulo() { this.statusi = StatusiTerminit.ANULUAR; }

    public void perfundo() { this.statusi = StatusiTerminit.PERFUNDUAR; }

    // Shënon terminin si të fshirë (thirret vetëm nga MenaxheriTermineve.fshiTerminin).
    public void fshi() { this.statusi = StatusiTerminit.FSHIRE; }

    // Zhvendosja: ndryshon datën dhe orën e fillimit dhe rillogarit mbarimin.
    // Rregullat (ndërrimi, mbivendosja) i kontrollon MenaxheriTermineve para se ta thërrasë këtë metodë.
    /** Zhvendos terminin në datë/orë të re dhe rillogarit orën e mbarimit. */
    public void zhvendos(LocalDate dataRe, LocalTime oraRe) {
        this.data = dataRe;
        this.oraFillimit = oraRe;
        this.oraMbarimit = oraRe.plusMinutes(sherbimi.getKohezgjatjaMinuta());
    }

    /**
     * Kontrollon mbivendosjen me një interval tjetër në të njëjtën datë.
     * Dy intervale mbivendosen kur secili fillon para se tjetri të mbarojë.
     * Nëse njëri mbaron saktë kur fillon tjetri (p.sh. 09:30 dhe 09:30), NUK mbivendosen.
     */
    public boolean mbivendosetMe(LocalDate dataTjeter, LocalTime fillimiTjeter, LocalTime mbarimiTjeter) {
        // Së pari: nëse janë data të ndryshme, nuk mund të mbivendosen.
        if (!data.equals(dataTjeter)) {
            return false;
        }
        // Kushti klasik i mbivendosjes së dy intervaleve: A fillon para se B të mbarojë DHE B fillon para se A të mbarojë.
        return oraFillimit.isBefore(mbarimiTjeter) && fillimiTjeter.isBefore(oraMbarimit);
    }

    /** Version i përshtatshëm: krahason me një termin tjetër. */
    public boolean mbivendosetMe(Termini tjeter) {
        return mbivendosetMe(tjeter.data, tjeter.oraFillimit, tjeter.oraMbarimit);
    }

    // toString(): një rresht me të gjitha të dhënat e terminit, për shfaqje në menu.
    @Override
    public String toString() {
        return "Termini " + kodiUnik + " (ID " + id + ") | " + data.format(FORMATI_DATES) + " " + oraFillimit + "-" + oraMbarimit
                + " | " + pacienti.getEmriPlote() + " | " + dentisti.getEmriPlote()
                + " | " + sherbimi.getEmri() + " (" + sherbimi.getCmimiFormatuar() + ")"
                + (shenimi.isEmpty() ? "" : " | Shënim: " + shenimi)
                + " | " + menyraRezervimit + " | " + statusi;
    }
}
