import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Klasa Perdoruesi: llogaria e një përdoruesi (recepsionist ose pacient) për kyçje.
 * Fjalëkalimi nuk ruhet si tekst i hapur, por si HASH SHA-256 (një "gjurmë" e pakthyeshme);
 * kështu klasa nuk e ruan dhe nuk e shfaq kurrë fjalëkalimin origjinal.
 * Një llogari pacienti lidhet me objektin Pacienti përmes fushës pacientiId.
 */
public class Perdoruesi {
    // Rregullat e regjistrimit: fjalëkalim minimumi 8 karaktere, username minimumi 3
    public static final int GJATESIA_MINIMALE_FJALEKALIMIT = 8;
    public static final int GJATESIA_MINIMALE_USERNAME = 3;

    // Identifikuesi i llogarisë
    private final int id;
    // Të dhënat e llogarisë; fushat janë final, pra nuk ndryshojnë pasi krijohet llogaria
    private final String emriPlote;
    private final String username;
    // Vetëm hash-i i fjalëkalimit ruhet, jo fjalëkalimi vetë
    private final String fjalekalimiHash;
    private final String email;
    // Roli: RECEPSIONIST ose PACIENT
    private final RoliPerdoruesit roli;
    private final Integer pacientiId;   // lidhja me Pacienti (vetëm për rolin PACIENT), përndryshe null

    // Konstruktori: validon të gjitha fushat (të detyrueshme, username >= 3 pa hapësira, fjalëkalim >= 8).
    // Nëse diçka mungon ose është e pavlefshme, hedh IllegalArgumentException me mesazh të qartë.
    public Perdoruesi(int id, String emriPlote, String username, String fjalekalimi,
                      String email, RoliPerdoruesit roli, Integer pacientiId) {
        if (emriPlote == null || emriPlote.trim().isEmpty()) {
            throw new IllegalArgumentException("Emri i plotë është i detyrueshëm.");
        }
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username është i detyrueshëm.");
        }
        if (username.trim().length() < GJATESIA_MINIMALE_USERNAME || username.trim().contains(" ")) {
            throw new IllegalArgumentException("Username duhet të ketë të paktën " + GJATESIA_MINIMALE_USERNAME
                    + " karaktere dhe pa hapësira.");
        }
        if (fjalekalimi == null || fjalekalimi.isEmpty()) {
            throw new IllegalArgumentException("Fjalëkalimi është i detyrueshëm.");
        }
        if (fjalekalimi.length() < GJATESIA_MINIMALE_FJALEKALIMIT) {
            throw new IllegalArgumentException("Fjalëkalimi duhet të ketë të paktën "
                    + GJATESIA_MINIMALE_FJALEKALIMIT + " karaktere.");
        }
        if (roli == null) {
            throw new IllegalArgumentException("Roli është i detyrueshëm.");
        }
        if (email != null && !email.trim().isEmpty() && !email.contains("@")) {
            throw new IllegalArgumentException("Email-i nuk është valid.");
        }
        this.id = id;
        this.emriPlote = emriPlote.trim();
        this.username = username.trim();
        this.fjalekalimiHash = hash(fjalekalimi);
        this.email = (email == null) ? "" : email.trim();
        this.roli = roli;
        this.pacientiId = pacientiId;
    }

    // Getter-at (nuk ka getter për fjalëkalimin, me qëllim)
    public int getId() { return id; }
    public String getEmriPlote() { return emriPlote; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public RoliPerdoruesit getRoli() { return roli; }
    public Integer getPacientiId() { return pacientiId; }

    // Kyçja: nuk krahasojmë tekste të hapura; hash-ojmë fjalëkalimin e dhënë dhe e krahasojmë me hash-in e ruajtur.
    /** Kontrollon nëse fjalëkalimi i dhënë përputhet me atë të ruajtur. */
    public boolean kontrolloFjalekalimin(String fjalekalimi) {
        return fjalekalimi != null && fjalekalimiHash.equals(hash(fjalekalimi));
    }

    // SHA-256 nga biblioteka standarde Java (MessageDigest): kthen tekstin në një varg heksadecimal.
    private static String hash(String tekst) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bajtet = md.digest(tekst.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bajtet) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 nuk është i disponueshëm.", e);
        }
    }

    // toString(): nuk përfshin fjalëkalimin.
    @Override
    public String toString() {
        return "Përdoruesi #" + id + ": " + emriPlote + " (" + username + ", " + roli + ")";
    }
}
