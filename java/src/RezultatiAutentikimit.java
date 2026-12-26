/**
 * Klasa RezultatiAutentikimit: rezultati i regjistrimit ose kyçjes (Login/Register).
 * Ka të njëjtën ide si RezultatiVeprimit, por në vend të terminit mban përdoruesin e kyçur.
 */
public class RezultatiAutentikimit {
    // true = kyçja/regjistrimi u pranua, false = u refuzua
    private final boolean sukses;
    // Mesazhi për përdoruesin
    private final String mesazhi;
    // Përdoruesi që u kyç ose u regjistrua (null kur dështon)
    private final Perdoruesi perdoruesi;

    // Konstruktor private: përdoren vetëm metodat statike më poshtë.
    private RezultatiAutentikimit(boolean sukses, String mesazhi, Perdoruesi perdoruesi) {
        this.sukses = sukses;
        this.mesazhi = mesazhi;
        this.perdoruesi = perdoruesi;
    }

    // Fabrikë për rezultat të suksesshëm
    public static RezultatiAutentikimit sukses(String mesazhi, Perdoruesi perdoruesi) {
        return new RezultatiAutentikimit(true, mesazhi, perdoruesi);
    }

    // Fabrikë për rezultat të refuzuar
    public static RezultatiAutentikimit deshtim(String mesazhi) {
        return new RezultatiAutentikimit(false, mesazhi, null);
    }

    public boolean isSukses() { return sukses; }
    public String getMesazhi() { return mesazhi; }
    public Perdoruesi getPerdoruesi() { return perdoruesi; }

    // toString(): [SUKSES] ose [REFUZUAR] + mesazhi
    @Override
    public String toString() {
        return (sukses ? "[SUKSES] " : "[REFUZUAR] ") + mesazhi;
    }
}
