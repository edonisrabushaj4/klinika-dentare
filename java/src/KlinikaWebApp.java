import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Klasa KlinikaWebApp: ndërfaqja WEB e modulit "Caktimi i termineve".
 *
 * IDEJA KRYESORE: kjo klasë NUK përmban rregulla biznesi. Ajo është thjesht një "fasadë" web
 * mbi të njëjtat klasa që përdor aplikacioni në konsolë (KlinikaDentareApp):
 *   - MenaxheriTermineve    -> rezervim, anulim, zhvendosje, orare të lira, të gjitha rregullat;
 *   - MenaxheriPerdoruesve  -> kyçja (SHA-256) dhe regjistrimi.
 * HttpServer (i ndërtuar në JDK, pa biblioteka të jashtme) pret kërkesat HTTP nga shfletuesi,
 * i lidh me metodat e kësaj klase (p.sh. POST /rezervo), dhe ne thërrasim metodat e menaxherëve.
 * Kështu çdo rregull (mbivendosje, ndërrim, e diela, datë e kaluar...) funksionon NJËSOJ
 * si në konsolë, sepse kodi i rregullave është i njëjtë.
 *
 * Nisja:  java -cp classes KlinikaWebApp        pastaj hapni  http://localhost:8080
 */
public class KlinikaWebApp {

    // ------------------------------------------------------------------
    // Të dhënat e aplikacionit (të njëjtat klasa si në versionin e konsolës)
    // ------------------------------------------------------------------
    private static final MenaxheriTermineve menaxheri = new MenaxheriTermineve();
    private static final MenaxheriPerdoruesve perdoruesit = new MenaxheriPerdoruesve(menaxheri);

    // Sesionet: çelësi = token-i i rastësishëm në cookie; vlera = përdoruesi i kyçur.
    // Ruhen vetëm në memorie dhe humbasin kur ndalet serveri.
    private static final Map<String, Perdoruesi> sesionet = new ConcurrentHashMap<>();
    // Mesazhet "flash": mesazh që shfaqet NJË herë pas një ridrejtimi (p.sh. pas rezervimit).
    private static final Map<String, String[]> mesazhetFlash = new ConcurrentHashMap<>();
    private static final SecureRandom rastesisht = new SecureRandom();
    private static final String EMRI_COOKIE = "KLINIKA_SESSION";

    // ------------------------------------------------------------------
    // Nisja e serverit
    // ------------------------------------------------------------------
    public static void main(String[] args) throws IOException {
        int porti = 8080;                       // porti standard; mund të ndryshohet me args[0]
        if (args.length > 0) {
            try {
                porti = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Porti i dhënë nuk është numër; përdoret 8080.");
            }
        }

        // Të dhënat shembull dhe llogaritë demo (njësoj si në konsolë)
        menaxheri.ngarkoTeDhenaShembull();
        menaxheri.ngarkoTermineShembull();
        perdoruesit.ngarkoLlogaritDemo();

        HttpServer serveri;
        try {
            serveri = HttpServer.create(new InetSocketAddress(porti), 0);
        } catch (IOException e) {
            System.out.println("Nuk mund të hapet porti " + porti + ". Ndoshta një program tjetër e përdor.");
            System.out.println("Provoni një port tjetër, p.sh.:  java -cp classes KlinikaWebApp 8081");
            return;
        }

        // Rrugët (URL-të): çdo adresë lidhet me një metodë që e trajton kërkesën.
        serveri.createContext("/", KlinikaWebApp::trajtoHyrjen);                 // faqja e kyçjes
        serveri.createContext("/login", KlinikaWebApp::trajtoKyçjen);            // POST kyçje
        serveri.createContext("/register", KlinikaWebApp::trajtoRegjistrimin);   // GET/POST regjistrim
        serveri.createContext("/logout", KlinikaWebApp::trajtoDaljen);           // çkyçja
        serveri.createContext("/dashboard", KlinikaWebApp::trajtoDashboard);     // faqja kryesore
        serveri.createContext("/rezervo", KlinikaWebApp::trajtoRezervimin);      // POST rezervim
        serveri.createContext("/anulo", KlinikaWebApp::trajtoAnulimin);          // POST anulim
        serveri.createContext("/zhvendos", KlinikaWebApp::trajtoZhvendosjen);    // POST ri-planifikim
        serveri.createContext("/fshi", KlinikaWebApp::trajtoFshirjen);           // POST fshirje
        serveri.createContext("/oraret", KlinikaWebApp::trajtoOraret);           // GET orare të lira
        serveri.createContext("/assets/", KlinikaWebApp::trajtoAsset);           // fotot lokale (assets/)
        serveri.createContext("/favicon.ico", KlinikaWebApp::trajtoFavicon);     // ikona e faqes (SVG)
        serveri.setExecutor(null);   // ekzekutim i thjeshtë, një kërkesë në radhë
        serveri.start();

        System.out.println("Serveri u nis! Hape ne shfletues: http://localhost:" + porti);
        System.out.println("(Per ta ndalur serverin shtypni Ctrl+C ne kete terminal.)");
    }

    // ==================================================================
    // TRAJTIMI I KËRKESAVE
    // ==================================================================

    /** GET / : nëse përdoruesi është i kyçur shkon te dashboard, përndryshe shfaq formularin e kyçjes. */
    private static void trajtoHyrjen(HttpExchange ex) throws IOException {
        if (!ex.getRequestURI().getPath().equals("/")) {          // adresë e panjohur
            pergjigju(ex, 404, faqjaMesazh("Faqja nuk u gjet", "Adresa e kërkuar nuk ekziston.", "/"));
            return;
        }
        if (perdoruesiIKycur(ex) != null) { ridrejto(ex, "/dashboard"); return; }
        String[] flash = merrFlash(ex);
        pergjigju(ex, 200, faqjaHyrje(false, flash, null));
    }

    /** GET/POST /register: formulari i regjistrimit dhe ruajtja e pacientit të ri. */
    private static void trajtoRegjistrimin(HttpExchange ex) throws IOException {
        if (eshtePost(ex)) {
            Map<String, String> f = lexoFormen(ex);
            // Thërrasim menaxherin e përdoruesve: ai validon, kontrollon username-in unik etj.
            RezultatiAutentikimit r = perdoruesit.regjistro(f.get("emri"), f.get("mbiemri"),
                    f.get("telefoni"), f.get("email"), f.get("username"), f.get("fjalekalimi"));
            if (r.isSukses()) {
                // Përdoruesi ende nuk është i kyçur, prandaj mesazhi i suksesit ruhet në një cookie të përkohshme
                ex.getResponseHeaders().add("Set-Cookie", "KLINIKA_MSG=" + URLEncoder.encode(r.getMesazhi(), StandardCharsets.UTF_8)
                        + "; Path=/; HttpOnly; Max-Age=60");
                ridrejto(ex, "/");
            } else {
                // Gabimi shfaqet në të njëjtën faqe, me të dhënat e plotësuara të ruajtura
                pergjigju(ex, 200, faqjaHyrje(true, new String[]{"gabim", r.getMesazhi()}, f));
            }
            return;
        }
        if (perdoruesiIKycur(ex) != null) { ridrejto(ex, "/dashboard"); return; }
        pergjigju(ex, 200, faqjaHyrje(true, merrFlash(ex), null));
    }

    /** POST /login: kontrollon kredencialet dhe krijon sesionin (cookie). */
    private static void trajtoKyçjen(HttpExchange ex) throws IOException {
        if (!eshtePost(ex)) { ridrejto(ex, "/"); return; }
        Map<String, String> f = lexoFormen(ex);
        RezultatiAutentikimit r = perdoruesit.kycu(f.get("username"), f.get("fjalekalimi"));
        if (!r.isSukses()) {
            pergjigju(ex, 200, faqjaHyrje(false, new String[]{"gabim", r.getMesazhi()}, f));
            return;
        }
        // Kyçje e suksesshme: krijojmë token të rastësishëm dhe e dërgojmë si cookie HttpOnly
        String token = tokenIRi();
        sesionet.put(token, r.getPerdoruesi());
        ex.getResponseHeaders().add("Set-Cookie", EMRI_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Lax");
        vendosFlashPer(token, "ok", r.getMesazhi());
        ridrejto(ex, "/dashboard");
    }

    /** GET /logout: heq sesionin dhe cookie-n. */
    private static void trajtoDaljen(HttpExchange ex) throws IOException {
        String token = tokeniNgaCookie(ex);
        if (token != null) { sesionet.remove(token); mesazhetFlash.remove(token); }
        ex.getResponseHeaders().add("Set-Cookie", EMRI_COOKIE + "=; Path=/; Max-Age=0; HttpOnly");
        ridrejto(ex, "/");
    }

    /** GET /dashboard: faqja kryesore me formularin e rezervimit, oraret e lira dhe listën e termineve. */
    private static void trajtoDashboard(HttpExchange ex) throws IOException {
        Perdoruesi u = kerkoKyçje(ex);
        if (u == null) return;
        Map<String, String> q = lexoQuery(ex);
        pergjigju(ex, 200, faqjaDashboard(u, merrFlash(ex), q));
    }

    /** GET /oraret: e njëjta faqe dashboard, por me rezultatet e orareve të lira (parametrat vijnë në URL). */
    private static void trajtoOraret(HttpExchange ex) throws IOException {
        ridrejto(ex, "/dashboard?" + (ex.getRequestURI().getRawQuery() == null ? "" : ex.getRequestURI().getRawQuery()) + "#oraret");
    }

    /** POST /rezervo: lexon formularin dhe ia kalon MenaxheriTermineve.rezervo(...). */
    private static void trajtoRezervimin(HttpExchange ex) throws IOException {
        Perdoruesi u = kerkoKyçje(ex);
        if (u == null || !kerkoPost(ex)) return;
        Map<String, String> f = lexoFormen(ex);

        Dentisti dentisti = menaxheri.gjejDentist(neInt(f.get("dentisti")));
        Sherbimi sherbimi = menaxheri.gjejSherbim(neInt(f.get("sherbimi")));
        LocalDate data = neDate(f.get("data"));
        LocalTime ora = neOre(f.get("ora"));
        // Shënimi i vizitës është opsional (çfarë duhet rregulluar); e kufizojmë në 200 karaktere
        String shenimi = f.get("shenimi") == null ? "" : f.get("shenimi").trim();
        if (shenimi.length() > 200) shenimi = shenimi.substring(0, 200);
        if (data == null || ora == null) {
            vendosFlash(ex, "gabim", "Data ose ora nuk është e vlefshme.");
            ridrejto(ex, "/dashboard");
            return;
        }

        RezultatiVeprimit r;
        if (u.getRoli() == RoliPerdoruesit.PACIENT) {
            // Pacienti rezervon vetëm për veten dhe gjithmonë ONLINE (si në konsolë)
            Pacienti vetja = menaxheri.gjejPacient(u.getPacientiId());
            r = menaxheri.rezervo(vetja, dentisti, sherbimi, data, ora, MenyraRezervimit.ONLINE, shenimi);
        } else {
            // Recepsionisti zgjedh pacientin dhe mënyrën e rezervimit
            Pacienti p = menaxheri.gjejPacient(neInt(f.get("pacienti")));
            MenyraRezervimit menyra = "ONLINE".equals(f.get("menyra")) ? MenyraRezervimit.ONLINE : MenyraRezervimit.NE_KLINIKE;
            r = menaxheri.rezervo(p, dentisti, sherbimi, data, ora, menyra, shenimi);
        }
        vendosFlash(ex, r.isSukses() ? "ok" : "gabim", r.getMesazhi());
        ridrejto(ex, "/dashboard");
    }

    /** POST /anulo: anulon një termin; pacienti mund të anulojë vetëm terminet e veta. */
    private static void trajtoAnulimin(HttpExchange ex) throws IOException {
        Perdoruesi u = kerkoKyçje(ex);
        if (u == null || !kerkoPost(ex)) return;
        int id = neInt(lexoFormen(ex).get("id"));
        if (!kaTeDrejte(u, id)) {
            vendosFlash(ex, "gabim", "Mund të ndryshoni vetëm terminet tuaja.");
        } else {
            RezultatiVeprimit r = menaxheri.anuloTerminin(id);
            vendosFlash(ex, r.isSukses() ? "ok" : "gabim", r.getMesazhi());
        }
        ridrejto(ex, "/dashboard");
    }

    /** POST /fshi: fshin një termin; pacienti mund të fshijë vetëm terminet e veta. */
    private static void trajtoFshirjen(HttpExchange ex) throws IOException {
        Perdoruesi u = kerkoKyçje(ex);
        if (u == null || !kerkoPost(ex)) return;
        int id = neInt(lexoFormen(ex).get("id"));
        if (!kaTeDrejte(u, id)) {
            // Pacienti tentoi të fshijë termin të dikujt tjetër
            vendosFlash(ex, "gabim", "Mund të ndryshoni vetëm terminet tuaja.");
        } else {
            // Logjika e fshirjes është te MenaxheriTermineve; këtu vetëm e thërrasim dhe shfaqim mesazhin
            RezultatiVeprimit r = menaxheri.fshiTerminin(id);
            vendosFlash(ex, r.isSukses() ? "ok" : "gabim", r.getMesazhi());
        }
        // parametri ?fshire=1 përdoret nga faqja për të theksuar seksionin "Terminet e fshira"
        ridrejto(ex, "/dashboard?fshire=1");
    }

    /** POST /zhvendos: ri-planifikon një termin (data/ora e re); me të njëjtat rregulla si rezervimi. */
    private static void trajtoZhvendosjen(HttpExchange ex) throws IOException {
        Perdoruesi u = kerkoKyçje(ex);
        if (u == null || !kerkoPost(ex)) return;
        Map<String, String> f = lexoFormen(ex);
        int id = neInt(f.get("id"));
        LocalDate data = neDate(f.get("data"));
        LocalTime ora = neOre(f.get("ora"));
        if (!kaTeDrejte(u, id)) {
            vendosFlash(ex, "gabim", "Mund të ndryshoni vetëm terminet tuaja.");
        } else if (data == null || ora == null) {
            vendosFlash(ex, "gabim", "Data ose ora e re nuk është e vlefshme.");
        } else {
            RezultatiVeprimit r = menaxheri.zhvendosTerminin(id, data, ora);
            vendosFlash(ex, r.isSukses() ? "ok" : "gabim", r.getMesazhi());
        }
        ridrejto(ex, "/dashboard");
    }

    // ==================================================================
    // SKEDARËT STATIKË (foto dhe favicon) - pa internet, gjithçka lokale
    // ==================================================================

    /**
     * GET /assets/... : dërgon fotot nga dosja assets/. Kërkon dosjen në direktorinë aktuale,
     * pastaj pranë classes/ dhe në fund te /workspace/klinika-dentare-terminet/assets/.
     * Emri i skedarit lejohet vetëm me shkronja, shifra, pikë, vizë; kështu nuk mund të kërkohen skedarë jashtë dosjes.
     */
    private static void trajtoAsset(HttpExchange ex) throws IOException {
        String emri = ex.getRequestURI().getPath().substring("/assets/".length());
        if (!emri.matches("[A-Za-z0-9._-]+") || emri.contains("..")) {
            ex.sendResponseHeaders(404, -1); ex.close(); return;
        }
        Path[] kandidatet = {
            Path.of("assets", emri),
            Path.of("..", "assets", emri),
            Path.of("/workspace/klinika-dentare-terminet/assets", emri)
        };
        for (Path p : kandidatet) {
            if (Files.isRegularFile(p)) {
                byte[] b = Files.readAllBytes(p);
                String lloji = emri.endsWith(".png") ? "image/png"
                        : emri.endsWith(".jpg") || emri.endsWith(".jpeg") ? "image/jpeg"
                        : emri.endsWith(".svg") ? "image/svg+xml" : "application/octet-stream";
                ex.getResponseHeaders().set("Content-Type", lloji);
                ex.getResponseHeaders().set("Cache-Control", "no-cache");
                ex.sendResponseHeaders(200, b.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(b); }
                return;
            }
        }
        ex.sendResponseHeaders(404, -1);
        ex.close();
    }

    /** GET /favicon.ico : ikonë SVG e vogël (dhëmb) që shfletuesi të mos shfaqë gabim në konsolë. */
    private static void trajtoFavicon(HttpExchange ex) throws IOException {
        String svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'>"
                + "<rect width='64' height='64' rx='14' fill='#0f8b8d'/>"
                + "<path d='M32 10c-7-5-18-2-19 8-1 8 3 12 4 19 1 6 1 15 5 17 4 2 5-6 6-11 1-4 7-4 8 0 1 5 2 13 6 11 4-2 4-11 5-17 1-7 5-11 4-19-1-10-12-13-19-8z' fill='#fff'/>"
                + "</svg>";
        byte[] b = svg.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "image/svg+xml");
        ex.sendResponseHeaders(200, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    // ==================================================================
    // NDIHMËS PËR SESIONIN, KËRKESËN DHE PËRGJIGJEN
    // ==================================================================

    private static boolean eshtePost(HttpExchange ex) { return "POST".equalsIgnoreCase(ex.getRequestMethod()); }

    /** Lejon vetëm POST; kthen false (dhe ridrejton) nëse kërkesa është GET. */
    private static boolean kerkoPost(HttpExchange ex) throws IOException {
        if (eshtePost(ex)) return true;
        ridrejto(ex, "/dashboard");
        return false;
    }

    /** Kthen përdoruesin e kyçur ose null. */
    private static Perdoruesi perdoruesiIKycur(HttpExchange ex) {
        String t = tokeniNgaCookie(ex);
        return t == null ? null : sesionet.get(t);
    }

    /** Nëse nuk është kyçur, ridrejton te faqja e hyrjes dhe kthen null. */
    private static Perdoruesi kerkoKyçje(HttpExchange ex) throws IOException {
        Perdoruesi u = perdoruesiIKycur(ex);
        if (u == null) ridrejto(ex, "/");
        return u;
    }

    /** Recepsionisti ka të drejtë mbi çdo termin; pacienti vetëm mbi të vetat. */
    private static boolean kaTeDrejte(Perdoruesi u, int terminiId) {
        if (u.getRoli() == RoliPerdoruesit.RECEPSIONIST) return true;
        return u.getPacientiId() != null && menaxheri.eshteTerminIPacientit(terminiId, u.getPacientiId());
    }

    private static String tokenIRi() {
        byte[] b = new byte[24];
        rastesisht.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    /** Lexon vlerën e cookie-t të sesionit nga koka "Cookie" e kërkesës. */
    private static String tokeniNgaCookie(HttpExchange ex) {
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String c : cookies) {
            for (String pjesa : c.split(";")) {
                String[] kv = pjesa.trim().split("=", 2);
                if (kv.length == 2 && kv[0].equals(EMRI_COOKIE)) return kv[1];
            }
        }
        return null;
    }

    // ---- Mesazhet flash (ruhen sipas token-it të sesionit, ose sipas një cookie-je të përkohshme para kyçjes) ----
    private static void vendosFlashPer(String celesi, String lloji, String teksti) {
        mesazhetFlash.put(celesi, new String[]{lloji, teksti});
    }

    private static void vendosFlash(HttpExchange ex, String lloji, String teksti) {
        String t = tokeniNgaCookie(ex);
        if (t != null) vendosFlashPer(t, lloji, teksti);
    }

    /** Kthen mesazhin flash dhe e fshin (shfaqet vetëm një herë). */
    private static String[] merrFlash(HttpExchange ex) {
        String t = tokeniNgaCookie(ex);
        if (t != null && mesazhetFlash.containsKey(t)) return mesazhetFlash.remove(t);
        // Mesazh i ruajtur në cookie-n e përkohshme (p.sh. pas regjistrimit): lexohet dhe fshihet menjëherë
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies != null) {
            for (String c : cookies) {
                for (String pjesa : c.split(";")) {
                    String[] kv = pjesa.trim().split("=", 2);
                    if (kv.length == 2 && kv[0].equals("KLINIKA_MSG")) {
                        ex.getResponseHeaders().add("Set-Cookie", "KLINIKA_MSG=; Path=/; Max-Age=0; HttpOnly");
                        return new String[]{"ok", URLDecoder.decode(kv[1], StandardCharsets.UTF_8)};
                    }
                }
            }
        }
        return null;
    }

    /** Lexon trupin e një formulari POST (application/x-www-form-urlencoded) në një hartë. */
    private static Map<String, String> lexoFormen(HttpExchange ex) throws IOException {
        String trupi = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return ndajCiftet(trupi);
    }

    /** Lexon parametrat nga URL-ja (p.sh. ?dentisti=1&data=2026-12-14). */
    private static Map<String, String> lexoQuery(HttpExchange ex) {
        String q = ex.getRequestURI().getRawQuery();
        return ndajCiftet(q == null ? "" : q);
    }

    private static Map<String, String> ndajCiftet(String tekst) {
        Map<String, String> harta = new HashMap<>();
        if (tekst.isEmpty()) return harta;
        for (String çift : tekst.split("&")) {
            String[] kv = çift.split("=", 2);
            String celesi = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String vlera = kv.length == 2 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            harta.put(celesi, vlera);
        }
        return harta;
    }

    private static int neInt(String s) {
        try { return Integer.parseInt(s == null ? "" : s.trim()); } catch (NumberFormatException e) { return -1; }
    }

    /** Data nga <input type="date"> vjen si vvvv-MM-dd (ISO). */
    private static LocalDate neDate(String s) {
        try { return (s == null || s.isBlank()) ? null : LocalDate.parse(s.trim()); } catch (DateTimeParseException e) { return null; }
    }

    /** Ora nga <input type="time"> vjen si HH:mm. */
    private static LocalTime neOre(String s) {
        try { return (s == null || s.isBlank()) ? null : LocalTime.parse(s.trim()); } catch (DateTimeParseException e) { return null; }
    }

    private static void pergjigju(HttpExchange ex, int kodi, String html) throws IOException {
        byte[] b = html.getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(kodi, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    private static void ridrejto(HttpExchange ex, String ku) throws IOException {
        ex.getResponseHeaders().set("Location", ku);
        ex.sendResponseHeaders(303, -1);
        ex.close();
    }

    // ==================================================================
    // NDËRTIMI I FAQEVE HTML (HTML/CSS i pastër, pa CDN, funksionon offline)
    // ==================================================================

    /** Siguron tekstin që vjen nga përdoruesi para se të vendoset në HTML (mbrojtje nga HTML i injektuar). */
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String vlera(Map<String, String> f, String celesi) {
        return f == null ? "" : esc(f.get(celesi));
    }

    private static final String CSS = """
        :root{--teal:#0f8b8d;--teal-d:#0b6b6d;--blue:#1565a8;--ink:#1d2b3a;--muted:#67808f;--bg:#eef5f7;--card:#fff;--radius:16px;
              --shadow:0 6px 22px rgba(15,80,110,.10);--shadow-h:0 12px 30px rgba(15,80,110,.18)}
        *{box-sizing:border-box}
        html{scroll-behavior:smooth}
        body{margin:0;font-family:'Segoe UI',system-ui,-apple-system,Arial,sans-serif;background:var(--bg);color:var(--ink)}
        a{color:var(--blue)}
        /* ---------- shiriti i sipërm ---------- */
        .top{position:sticky;top:0;z-index:20;background:linear-gradient(90deg,#0b6b6d,#12868f 55%,#1e88c7);color:#fff;
             padding:12px 26px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;
             box-shadow:0 3px 14px rgba(0,0,0,.15)}
        .brand{display:flex;align-items:center;gap:10px;font-weight:700;font-size:19px;letter-spacing:.2px}
        .brand svg{width:30px;height:30px}
        .top .user{font-size:14px;display:flex;align-items:center;gap:10px}
        .role{background:rgba(255,255,255,.2);padding:3px 10px;border-radius:20px;font-size:12px;font-weight:600}
        .top .user a{color:#fff;text-decoration:none;border:1px solid rgba(255,255,255,.6);padding:5px 12px;border-radius:20px;transition:.2s}
        .top .user a:hover{background:#fff;color:var(--teal-d)}
        .wrap{max-width:1180px;margin:22px auto;padding:0 16px}
        /* ---------- kartat ---------- */
        .card{background:var(--card);border-radius:var(--radius);box-shadow:var(--shadow);padding:22px;margin-bottom:20px;
              transition:transform .25s ease, box-shadow .25s ease;animation:fadeInUp .55s ease both}
        .card:hover{transform:translateY(-3px);box-shadow:var(--shadow-h)}
        .card h2{margin:0 0 14px;font-size:18px;color:var(--teal-d);border-bottom:2px solid #e3eef7;padding-bottom:8px;display:flex;align-items:center;gap:8px}
        .grid{display:grid;grid-template-columns:1fr 1fr;gap:20px}
        @media(max-width:850px){.grid{grid-template-columns:1fr}}
        /* ---------- formularët ---------- */
        label{display:block;font-size:13px;font-weight:600;margin:10px 0 4px;color:#345}
        input,select{width:100%;padding:10px 12px;border:1.5px solid #c9dbe4;border-radius:10px;font-size:14px;background:#fff;
                     transition:border-color .2s, box-shadow .2s}
        input:focus,select:focus{outline:none;border-color:var(--teal);box-shadow:0 0 0 4px rgba(15,139,141,.18)}
        input:disabled{background:#eef3f6;color:#567}
        /* ---------- butonat ---------- */
        .btn{position:relative;overflow:hidden;display:inline-block;border:0;border-radius:10px;padding:9px 16px;font-size:14px;font-weight:600;
             cursor:pointer;text-decoration:none;transition:transform .15s ease, box-shadow .2s ease, filter .2s}
        .btn:hover{transform:translateY(-1px);filter:brightness(1.06)}
        .btn:active{transform:scale(.97)}
        .btn-p{background:linear-gradient(90deg,var(--teal),#1e88c7);color:#fff;margin-top:14px;box-shadow:0 4px 12px rgba(15,139,141,.3)}
        .btn-d{background:#f0a53a;color:#fff;padding:5px 11px;font-size:12px}
        .btn-s{background:#e3f1f4;color:var(--teal-d);padding:5px 11px;font-size:12px}
        .btn-fshi{background:#d64545;color:#fff;padding:5px 11px;font-size:12px}
        .ripple{position:absolute;border-radius:50%;background:rgba(255,255,255,.55);transform:scale(0);animation:ripple .6s ease-out;pointer-events:none}
        @keyframes ripple{to{transform:scale(3.2);opacity:0}}
        /* ---------- mesazhet ---------- */
        .banner{position:relative;padding:13px 44px 13px 16px;border-radius:12px;margin-bottom:18px;font-size:14px;font-weight:500;
                animation:slideDown .45s cubic-bezier(.2,.9,.3,1.2) both;box-shadow:var(--shadow)}
        .banner .x{position:absolute;right:10px;top:50%;transform:translateY(-50%);border:0;background:transparent;font-size:20px;cursor:pointer;color:inherit;opacity:.7}
        .banner .x:hover{opacity:1}
        .banner.hide{animation:fadeOut .3s ease forwards}
        .ok{background:#e3f5e6;border-left:5px solid #3a9d4f;color:#1f5e2c}
        .gabim{background:#fdecea;border-left:5px solid #d9534f;color:#8a2622}
        @keyframes slideDown{from{opacity:0;transform:translateY(-18px)}to{opacity:1;transform:translateY(0)}}
        @keyframes fadeOut{to{opacity:0;transform:translateY(-10px);max-height:0;margin:0;padding-top:0;padding-bottom:0}}
        @keyframes fadeInUp{from{opacity:0;transform:translateY(18px)}to{opacity:1;transform:translateY(0)}}
        @keyframes fadeIn{from{opacity:0}to{opacity:1}}
        /* ---------- tabelat ---------- */
        table{width:100%;border-collapse:collapse;font-size:13.5px}
        th{background:#e6f2f4;color:var(--teal-d);text-align:left;font-size:12.5px;text-transform:uppercase;letter-spacing:.4px}
        th,td{padding:10px 10px;border-bottom:1px solid #e6eef2;vertical-align:top}
        tbody tr, table tr{transition:background .2s}
        table tr:hover td{background:#f4fafb}
        tbody tr{animation:fadeInUp .45s ease both}
        .pill{display:inline-block;padding:3px 11px;border-radius:20px;font-size:12px;font-weight:700;white-space:nowrap}
        .s-REZERVUAR{background:#dff3e3;color:#1f7a35}
        .s-ANULUAR{background:#fff1d6;color:#9a6400}
        .s-PERFUNDUAR{background:#eceff1;color:#455a64}
        .s-FSHIRE{background:#fbdede;color:#a32424}
        .slots{display:flex;flex-wrap:wrap;gap:6px;margin-top:10px}
        .slot{background:#e3f1f4;color:var(--teal-d);border-radius:8px;padding:6px 10px;font-size:13px;font-weight:600;transition:.2s;animation:fadeInUp .4s ease both}
        .slot:hover{background:var(--teal);color:#fff;transform:translateY(-2px)}
        .muted{color:var(--muted);font-size:13px}
        details summary{cursor:pointer;color:var(--teal-d);font-size:12px;margin-top:4px}
        .inline{display:flex;gap:6px;align-items:center;margin-top:6px;animation:fadeIn .3s ease}
        .inline input{padding:5px;font-size:12px}
        .veprime{display:flex;flex-wrap:wrap;gap:5px;align-items:flex-start}
        /* ---------- hero i dashboard-it ---------- */
        .hero{position:relative;border-radius:20px;overflow:hidden;min-height:190px;margin-bottom:20px;color:#fff;
              background:#0b6b6d url('/assets/dentist-team.png') center/cover no-repeat;box-shadow:var(--shadow-h);animation:fadeInUp .6s ease both}
        .hero::before{content:"";position:absolute;inset:0;background:linear-gradient(90deg,rgba(8,80,84,.92) 0%,rgba(15,139,141,.72) 45%,rgba(30,136,199,.35) 100%)}
        .hero .txt{position:relative;padding:30px 32px;max-width:640px}
        .hero h2{margin:0 0 6px;font-size:26px}
        .hero p{margin:0;opacity:.95}
        /* ---------- statistikat ---------- */
        .stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(185px,1fr));gap:16px;margin-bottom:20px}
        .stat{background:#fff;border-radius:var(--radius);box-shadow:var(--shadow);padding:16px 18px;display:flex;align-items:center;gap:14px;
              transition:transform .25s, box-shadow .25s;animation:fadeInUp .55s ease both}
        .stat:hover{transform:translateY(-4px);box-shadow:var(--shadow-h)}
        .stat .ico{width:46px;height:46px;border-radius:14px;display:flex;align-items:center;justify-content:center;font-size:22px;flex:none}
        .stat .num{font-size:26px;font-weight:800;line-height:1}
        .stat .lbl{font-size:12.5px;color:var(--muted);margin-top:3px}
        .i1{background:#dff3e3}.i2{background:#fff1d6}.i3{background:#fbdede}.i4{background:#e0eefb}
        .i5{background:#e6f4ea}
        .stats .stat:nth-child(2){animation-delay:.08s}.stats .stat:nth-child(3){animation-delay:.16s}.stats .stat:nth-child(4){animation-delay:.24s}.stats .stat:nth-child(5){animation-delay:.32s}
        /* ---------- kodet unike, çmimet, parapamja ---------- */
        .kodi{display:inline-block;font-family:Consolas,'Courier New',monospace;font-size:12px;font-weight:700;letter-spacing:.3px;
              background:#e8f0fb;color:#1b4f8f;border:1px solid #c6d9f2;border-radius:8px;padding:3px 8px;white-space:nowrap}
        .kodi.k-sm{font-size:11px;padding:1px 6px;background:#eef6f6;color:#0b6b6d;border-color:#cfe5e6}
        .sub{display:block;margin-top:3px}
        .shenim{display:block;margin-top:4px;font-size:12px;color:#5a6f7d;font-style:italic}
        .cmim{font-weight:700;color:#0b6b6d;white-space:nowrap}
        .preview{margin-top:10px;border:1.5px dashed #8fc9cc;background:linear-gradient(135deg,#f2fafb,#eaf4fc);border-radius:12px;padding:12px 14px;
                 animation:fadeInUp .4s ease both}
        .preview.flash{animation:previewPop .45s ease}
        @keyframes previewPop{0%{transform:scale(.97);opacity:.4}100%{transform:scale(1);opacity:1}}
        .preview .row{display:flex;gap:10px;flex-wrap:wrap;margin-bottom:6px}
        .preview .chip{background:#fff;border-radius:20px;padding:4px 12px;font-size:13px;font-weight:700;box-shadow:0 1px 4px rgba(15,80,110,.12)}
        .preview .chip.pr{color:#0b6b6d}
        .preview .pd{font-size:13px;color:#33495a}
        textarea{width:100%;padding:10px 12px;border:1.5px solid #c9dbe4;border-radius:10px;font-size:14px;font-family:inherit;resize:vertical;min-height:62px;
                 transition:border-color .2s, box-shadow .2s}
        textarea:focus{outline:none;border-color:var(--teal);box-shadow:0 0 0 4px rgba(15,139,141,.18)}
        .filtri{display:grid;grid-template-columns:2fr 1fr auto auto;gap:10px;align-items:end;margin-bottom:14px}
        @media(max-width:850px){.filtri{grid-template-columns:1fr}}
        .filtri label{margin-top:0}
        .filtri .btn{margin-top:0}
        .btn-reset{background:#eceff1;color:#455a64;padding:10px 14px}
        tfoot td{font-weight:700;background:#f4fafb}
        /* ---------- seksioni i fshirë ---------- */
        .card-fshira{border-top:4px solid #d64545}
        .card-fshira h2{color:#a32424}
        .card-fshira.highlight{animation:fadeInUp .55s ease both, pulse 1.6s ease .3s 2}
        @keyframes pulse{0%,100%{box-shadow:var(--shadow)}50%{box-shadow:0 0 0 6px rgba(214,69,69,.28),var(--shadow-h)}}
        /* ---------- faqja e hyrjes (split) ---------- */
        body.auth-body{background:#eef5f7}
        .split{display:grid;grid-template-columns:1.05fr .95fr;min-height:100vh}
        @media(max-width:920px){.split{grid-template-columns:1fr}.hero-side{min-height:320px}}
        .hero-side{position:relative;color:#fff;background:#062a3a url('/assets/klinika-hero.png') center/cover no-repeat;display:flex;align-items:flex-end;overflow:hidden}
        .hero-side::before{content:"";position:absolute;inset:0;background:linear-gradient(165deg,rgba(6,42,58,.42) 0%,rgba(8,70,86,.62) 45%,rgba(5,26,48,.88) 100%)}
        .hero-side::after{content:"";position:absolute;width:420px;height:420px;border-radius:50%;right:-140px;top:-140px;background:radial-gradient(circle,rgba(60,200,210,.28),transparent 70%)}
        .hero-side .in{position:relative;z-index:1;padding:56px;animation:fadeInUp .7s ease both;width:100%}
        .logo-badge{display:inline-flex;align-items:center;justify-content:center;width:76px;height:76px;border-radius:22px;
                    background:rgba(255,255,255,.16);border:1px solid rgba(255,255,255,.38);backdrop-filter:blur(10px);
                    box-shadow:0 10px 30px rgba(0,0,0,.25);animation:floaty 5s ease-in-out infinite}
        .logo-badge svg{width:50px;height:50px}
        @keyframes floaty{0%,100%{transform:translateY(0)}50%{transform:translateY(-7px)}}
        .hero-side h1{font-size:38px;margin:20px 0 10px;line-height:1.15;letter-spacing:-.3px;text-shadow:0 2px 14px rgba(0,0,0,.35)}
        .hero-side p{font-size:17px;opacity:.95;max-width:470px;margin:0;line-height:1.55}
        .badges{display:flex;flex-wrap:wrap;gap:10px;margin-top:24px}
        .badge{display:inline-flex;align-items:center;gap:7px;background:rgba(255,255,255,.16);border:1px solid rgba(255,255,255,.36);
               padding:8px 14px;border-radius:24px;font-size:13.5px;font-weight:600;backdrop-filter:blur(10px);
               box-shadow:0 4px 14px rgba(0,0,0,.12);transition:transform .25s, background .25s;animation:fadeInUp .6s ease both}
        .badge:hover{transform:translateY(-3px);background:rgba(255,255,255,.26)}
        .badges .badge:nth-child(2){animation-delay:.1s}.badges .badge:nth-child(3){animation-delay:.2s}.badges .badge:nth-child(4){animation-delay:.3s}
        .form-side{display:flex;align-items:center;justify-content:center;padding:36px 22px;position:relative;overflow:hidden;
                   background:radial-gradient(circle at 12% 10%,rgba(15,139,141,.20),transparent 42%),
                              radial-gradient(circle at 92% 88%,rgba(30,136,199,.22),transparent 45%),
                              linear-gradient(160deg,#f4fafb 0%,#e6f1f6 100%)}
        .form-side::before,.form-side::after{content:"";position:absolute;border-radius:50%;filter:blur(2px);pointer-events:none}
        .form-side::before{width:220px;height:220px;left:-80px;bottom:-70px;background:rgba(15,139,141,.10)}
        .form-side::after{width:160px;height:160px;right:-50px;top:-50px;background:rgba(30,136,199,.10)}
        .glass{position:relative;z-index:1;width:100%;max-width:470px;background:rgba(255,255,255,.92);backdrop-filter:blur(16px);
               border:1px solid rgba(255,255,255,.9);outline:1px solid rgba(15,80,110,.07);border-radius:24px;
               box-shadow:0 24px 60px rgba(8,50,80,.16),0 2px 6px rgba(8,50,80,.06);padding:34px 34px 28px;animation:fadeInUp .6s ease both}
        @media(max-width:520px){.glass{padding:24px 18px}}
        .tabs{position:relative;display:flex;background:#e6f1f4;border-radius:999px;padding:5px;margin-bottom:22px;border:1px solid #d6e6eb}
        .tabs .ind{position:absolute;top:5px;bottom:5px;left:5px;width:calc(50% - 5px);background:linear-gradient(90deg,var(--teal),#1e88c7);
                   border-radius:999px;transition:transform .4s cubic-bezier(.3,.8,.3,1.05);box-shadow:0 4px 12px rgba(15,139,141,.32)}
        .tabs.reg .ind{transform:translateX(100%)}
        .tabs button{position:relative;z-index:1;flex:1;border:0;background:transparent;cursor:pointer;text-align:center;padding:11px;border-radius:999px;
                     color:var(--teal-d);font-weight:700;font-size:15px;font-family:inherit;transition:color .3s}
        .tabs button.akt{color:#fff}
        .pane{animation:slideInR .45s cubic-bezier(.2,.8,.3,1) both}
        .pane.left{animation-name:slideInL}
        @keyframes slideInR{from{opacity:0;transform:translateX(28px)}to{opacity:1;transform:translateX(0)}}
        @keyframes slideInL{from{opacity:0;transform:translateX(-28px)}to{opacity:1;transform:translateX(0)}}
        .glass h2{margin:0 0 4px;color:var(--teal-d);font-size:25px;letter-spacing:-.2px}
        .glass .sub-t{margin:0 0 6px;color:var(--muted);font-size:14px}
        .glass label{font-size:13px;margin:13px 0 5px}
        .f2{display:grid;grid-template-columns:1fr 1fr;gap:0 14px}
        @media(max-width:480px){.f2{grid-template-columns:1fr}}
        .fld{position:relative}
        .fld .ic{position:absolute;left:13px;top:50%;transform:translateY(-50%);width:18px;height:18px;color:#7b96a4;pointer-events:none;transition:color .2s}
        .fld:focus-within .ic{color:var(--teal)}
        .fld input{padding:12px 14px 12px 42px;border-radius:12px;background:#fbfdfe;font-size:14.5px}
        .fld.pw input{padding-right:46px}
        .fld input:focus{background:#fff}
        .eye{position:absolute;right:6px;top:50%;transform:translateY(-50%);border:0;background:transparent;cursor:pointer;padding:6px;border-radius:8px;color:#7b96a4;display:flex;transition:.2s}
        .eye:hover{color:var(--teal-d);background:#e6f1f4}
        .eye svg{width:20px;height:20px}
        .pwrow{display:flex;justify-content:space-between;align-items:center}
        .cnt{font-size:11.5px;font-weight:700;padding:2px 9px;border-radius:999px;background:#eceff1;color:#607d8b;transition:background .3s,color .3s,transform .3s}
        .cnt.ok{background:#dff3e3;color:#1f7a35;animation:pop .35s ease}
        @keyframes pop{0%{transform:scale(.8)}60%{transform:scale(1.12)}100%{transform:scale(1)}}
        .btn-full{display:block;width:100%;margin-top:20px;padding:13px 16px;font-size:15.5px;border-radius:12px}
        .switch{text-align:center;margin:16px 0 0;font-size:14px;color:#4d6573}
        .lnk{border:0;background:none;padding:0;font:inherit;font-weight:700;color:var(--teal-d);cursor:pointer;text-decoration:none;position:relative}
        .lnk::after{content:"";position:absolute;left:0;right:0;bottom:-2px;height:2px;background:currentColor;transform:scaleX(0);transform-origin:left;transition:transform .25s}
        .lnk:hover::after{transform:scaleX(1)}
        .fld input.fill-anim{animation:fillGlow 1.1s ease}
        @keyframes fillGlow{0%{box-shadow:0 0 0 5px rgba(15,139,141,.35);background:#e9f8f6}100%{box-shadow:0 0 0 0 rgba(15,139,141,0)}}
        @media (prefers-reduced-motion: reduce){*{animation:none!important;transition:none!important}}
        """;

    /** JavaScript i lehtë (pa biblioteka): ripple te butonat, mbyllja e mesazheve dhe theksimi i seksionit të fshirë. */
    private static final String JS = """
        <script>
        document.addEventListener('click', function (e) {
          var b = e.target.closest('.btn');
          if (b) {                                   // efekt ripple: rreth që zgjerohet nga pika e klikimit
            var r = b.getBoundingClientRect(), d = Math.max(r.width, r.height);
            var s = document.createElement('span');
            s.className = 'ripple';
            s.style.width = s.style.height = d + 'px';
            s.style.left = (e.clientX - r.left - d / 2) + 'px';
            s.style.top = (e.clientY - r.top - d / 2) + 'px';
            b.appendChild(s);
            setTimeout(function () { s.remove(); }, 650);
          }
          var x = e.target.closest('.banner .x');
          if (x) { var bn = x.parentElement; bn.classList.add('hide'); setTimeout(function () { bn.remove(); }, 300); }
        });
        // Parapamja e shërbimit: çmimi, kohëzgjatja dhe çfarë përfshin trajtimi, e përditësuar menjëherë kur ndryshon zgjedhja
        function perditesoParapamjen() {
          var sel = document.getElementById('sherbimiSel'), box = document.getElementById('parapamja');
          if (!sel || !box) return;
          var o = sel.options[sel.selectedIndex];
          document.getElementById('ppCmimi').textContent = o.getAttribute('data-cmimi');
          document.getElementById('ppKohe').textContent = o.getAttribute('data-minuta') + ' min';
          document.getElementById('ppPershkrimi').textContent = o.getAttribute('data-pershkrimi') || '-';
          box.classList.remove('flash'); void box.offsetWidth; box.classList.add('flash');   // rinis animacionin
        }
        document.addEventListener('change', function (e) { if (e.target && e.target.id === 'sherbimiSel') perditesoParapamjen(); });

        /* ---------- faqja e kyçjes / regjistrimit ---------- */
        function ndryshoTab(reg) {
          var tabs = document.querySelector('.tabs');
          if (!tabs) return;
          var l = document.getElementById('paneLogin'), r = document.getElementById('paneReg');
          var show = reg ? r : l, hide = reg ? l : r;
          if (show.hidden === false) return;
          hide.hidden = true;
          show.hidden = false;
          show.classList.remove('left');
          if (!reg) show.classList.add('left');
          show.style.animation = 'none'; void show.offsetWidth; show.style.animation = '';   // rinis animacionin
          tabs.classList.toggle('reg', reg);
          document.getElementById('tabLogin').classList.toggle('akt', !reg);
          document.getElementById('tabReg').classList.toggle('akt', reg);
          if (history.replaceState) history.replaceState(null, '', reg ? '/register' : '/');
          document.title = (reg ? 'Regjistrohu' : 'Kyçu') + ' - Klinika Dentare';
          var f = show.querySelector('input:not([type=hidden])');
          if (f) setTimeout(function () { f.focus({preventScroll: true}); }, 120);
        }
        function perditesoNumruesin() {
          var i = document.getElementById('regPass'), c = document.getElementById('passCount');
          if (!i || !c) return;
          var n = i.value.length, ok = n >= 8;
          c.textContent = (ok ? '\u2713 ' : '') + n + ' / 8 karaktere';
          var ishte = c.classList.contains('ok');
          c.classList.toggle('ok', ok);
          if (ok && !ishte) { c.classList.remove('ok'); void c.offsetWidth; c.classList.add('ok'); }
        }
        document.addEventListener('input', function (e) { if (e.target && e.target.id === 'regPass') perditesoNumruesin(); });
        document.addEventListener('click', function (e) {
          var t = e.target.closest('[data-tab]');
          if (t) { e.preventDefault(); ndryshoTab(t.getAttribute('data-tab') === 'reg'); }
          var eye = e.target.closest('.eye');
          if (eye) {
            var inp = eye.parentElement.querySelector('input');
            var shfaq = inp.type === 'password';
            inp.type = shfaq ? 'text' : 'password';
            eye.innerHTML = shfaq ? eye.getAttribute('data-off') : eye.getAttribute('data-on');
            eye.setAttribute('aria-label', shfaq ? 'Fshih fjalëkalimin' : 'Shfaq fjalëkalimin');
          }
        });
        window.addEventListener('DOMContentLoaded', function () {
          perditesoParapamjen();
          perditesoNumruesin();
          // pas një fshirjeje, seksioni "Terminet e fshira" theksohet dhe shfaqet në ekran
          if (new URLSearchParams(location.search).get('fshire') === '1') {
            var sec = document.getElementById('fshira');
            if (sec) { sec.classList.add('highlight'); sec.scrollIntoView({behavior: 'smooth', block: 'center'}); }
          }
        });
        </script>
        """;

    /** Ikona e dhëmbit si SVG inline (përdoret te logo). */
    private static final String LOGO_SVG = "<svg class=\"logo\" viewBox=\"0 0 64 64\" xmlns=\"http://www.w3.org/2000/svg\" aria-hidden=\"true\">"
            + "<rect width=\"64\" height=\"64\" rx=\"14\" fill=\"rgba(255,255,255,.18)\"/>"
            + "<path d=\"M32 10c-7-5-18-2-19 8-1 8 3 12 4 19 1 6 1 15 5 17 4 2 5-6 6-11 1-4 7-4 8 0 1 5 2 13 6 11 4-2 4-11 5-17 1-7 5-11 4-19-1-10-12-13-19-8z\" fill=\"#fff\"/></svg>";


    /** Korniza e faqeve të brendshme (dashboard): koka, CSS, shiriti i sipërm dhe JavaScript. */
    private static String korniza(String titulli, Perdoruesi u, String permbajtja) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"sq\"><head><meta charset=\"UTF-8\">")
          .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
          .append("<link rel=\"icon\" href=\"/favicon.ico\">")
          .append("<title>").append(esc(titulli)).append(" - Klinika Dentare</title><style>").append(CSS).append("</style></head><body>");
        sb.append("<div class=\"top\"><div class=\"brand\">").append(LOGO_SVG.replace(" class=\"logo\"", "")).append("<span>Klinika Dentare &middot; Caktimi i termineve</span></div>");
        if (u != null) {
            sb.append("<div class=\"user\">I kyçur: <b>").append(esc(u.getEmriPlote())).append("</b> <span class=\"role\">")
              .append(esc(u.getRoli().getEtiketa())).append("</span> <a href=\"/logout\">Çkyçu</a></div>");
        }
        sb.append("</div><div class=\"wrap\">").append(permbajtja).append("</div>").append(JS).append("</body></html>");
        return sb.toString();
    }

    /** Mesazhi (banner) i animuar me buton mbylljeje. */
    private static String banner(String[] flash) {
        if (flash == null) return "";
        boolean ok = "ok".equals(flash[0]);
        return "<div class=\"banner " + (ok ? "ok" : "gabim") + "\">" + (ok ? "✔ " : "⚠ ") + esc(flash[1])
                + "<button type=\"button\" class=\"x\" aria-label=\"Mbyll\">&times;</button></div>";
    }

    private static String faqjaMesazh(String titulli, String teksti, String lidhja) {
        return korniza(titulli, null, "<div class=\"card\"><h2>" + esc(titulli) + "</h2><p>" + esc(teksti)
                + "</p><a href=\"" + lidhja + "\">Kthehu</a></div>");
    }

    // ---------- Ikona SVG inline për fushat e formularit (pa biblioteka të jashtme) ----------
    private static String ikona(String lloji) {
        String path;
        switch (lloji) {
            case "user": path = "<circle cx='12' cy='8' r='4'/><path d='M4 21c0-4 3.6-7 8-7s8 3 8 7'/>"; break;
            case "lock": path = "<rect x='5' y='11' width='14' height='10' rx='2'/><path d='M8 11V7a4 4 0 0 1 8 0v4'/>"; break;
            case "phone": path = "<path d='M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2'/>"; break;
            case "mail": path = "<rect x='3' y='5' width='18' height='14' rx='2'/><path d='M3 7l9 6 9-6'/>"; break;
            case "id": path = "<rect x='3' y='5' width='18' height='14' rx='2'/><circle cx='9' cy='11' r='2'/><path d='M6 16c.6-1.6 1.7-2.5 3-2.5s2.4.9 3 2.5M15 9h4M15 13h3'/>"; break;
            default: path = "";
        }
        return "<svg class=\"ic\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.9\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\">" + path + "</svg>";
    }

    private static final String EYE_ON = "<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.9\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z\"/><circle cx=\"12\" cy=\"12\" r=\"3\"/></svg>";
    private static final String EYE_OFF = "<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.9\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M3 3l18 18\"/><path d=\"M10.6 5.2A10.6 10.6 0 0 1 12 5c6.4 0 10 7 10 7a17 17 0 0 1-3.2 4M6.6 6.6A17 17 0 0 0 2 12s3.6 7 10 7a10 10 0 0 0 5.4-1.6\"/><path d=\"M9.9 9.9a3 3 0 0 0 4.2 4.2\"/></svg>";

    /** Fushë me ikonë inline: etiketa + input. */
    private static String fusha(String etiketa, String ikona, String attrs) {
        return "<div><label>" + etiketa + "</label><div class=\"fld\">" + ikona(ikona) + "<input " + attrs + "></div></div>";
    }

    /** Fushë fjalëkalimi me ikonë dryni dhe buton syri për shfaqje/fshehje. */
    private static String fushaFjalekalimi(String id, String vleraAttr) {
        return "<div class=\"fld pw\">" + ikona("lock") + "<input type=\"password\" id=\"" + id + "\" name=\"fjalekalimi\" " + vleraAttr + " required>"
                + "<button type=\"button\" class=\"eye\" aria-label=\"Shfaq fjalëkalimin\" data-on=\"" + EYE_ON.replace("\"", "'")
                + "\" data-off=\"" + EYE_OFF.replace("\"", "'") + "\">" + EYE_ON + "</button></div>";
    }

    /** Faqja e kyçjes (regjistrim = false) ose e regjistrimit (regjistrim = true): dizajn "split" me foto majtas.
     *  Të dyja format janë në të njëjtën faqe; tab-et dhe lidhjet i ndërrojnë me animacion, pa ringarkim. */
    private static String faqjaHyrje(boolean regjistrim, String[] flash, Map<String, String> f) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"sq\"><head><meta charset=\"UTF-8\">")
          .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
          .append("<link rel=\"icon\" href=\"/favicon.ico\">")
          .append("<title>").append(regjistrim ? "Regjistrohu" : "Kyçu").append(" - Klinika Dentare</title><style>").append(CSS).append("</style></head><body class=\"auth-body\">");
        sb.append("<div class=\"split\">");
        // ---------- Ana e majtë: foto e klinikës me mbulesë gradient të errët dhe marka ----------
        sb.append("<div class=\"hero-side\"><div class=\"in\"><span class=\"logo-badge\">").append(LOGO_SVG).append("</span>")
          .append("<h1>Klinika Dentare &mdash; Sistemi i Termineve</h1>")
          .append("<p>Rezervoni, ri-planifikoni dhe menaxhoni terminet tuaja shpejt, me çmime transparente dhe pa mbivendosje.</p>")
          .append("<div class=\"badges\"><span class=\"badge\">🕗 Dy ndërrime 08–20</span>")
          .append("<span class=\"badge\">✅ Pa mbivendosje</span><span class=\"badge\">💶 Çmime transparente</span>")
          .append("<span class=\"badge\">🌐 Rezervim Online</span></div></div></div>");
        // ---------- Ana e djathtë: karta me tab-et Kyçu / Regjistrohu ----------
        sb.append("<div class=\"form-side\"><div class=\"glass\">");
        sb.append("<div class=\"tabs").append(regjistrim ? " reg" : "").append("\" role=\"tablist\"><span class=\"ind\"></span>")
          .append("<button type=\"button\" role=\"tab\" id=\"tabLogin\" data-tab=\"login\" class=\"").append(regjistrim ? "" : "akt").append("\">Kyçu</button>")
          .append("<button type=\"button\" role=\"tab\" id=\"tabReg\" data-tab=\"reg\" class=\"").append(regjistrim ? "akt" : "").append("\">Regjistrohu</button></div>");
        sb.append(banner(flash));

        // ----- Paneli Kyçu -----
        String fUser = regjistrim ? "" : vlera(f, "username");   // pas regjistrimi të dështuar, username i regjistrimit nuk duhet te kyçja
        sb.append("<div class=\"pane\" id=\"paneLogin\"").append(regjistrim ? " hidden" : "").append(">");
        sb.append("<h2>Mirë se vini!</h2><p class=\"sub-t\">Kyçuni me email ose username për të menaxhuar terminet tuaja.</p>")
          .append("<form method=\"post\" action=\"/login\">")
          .append(fusha("Email ose Username", "user", "id=\"loginUser\" name=\"username\" placeholder=\"emri@test.com\" value=\"" + fUser + "\" autocomplete=\"username\" required" + (regjistrim ? "" : " autofocus")))
          .append("<label>Fjalëkalimi</label>").append(fushaFjalekalimi("loginPass", "autocomplete=\"current-password\""))
          .append("<button class=\"btn btn-p btn-full\" type=\"submit\">Kyçu në sistem</button></form>")
          .append("<p class=\"switch\">Nuk ke ende llogari? <button type=\"button\" class=\"lnk\" data-tab=\"reg\">Regjistrohu këtu</button></p>");
        sb.append("</div>");   // fundi i panelit Kyçu

        // ----- Paneli Regjistrohu -----
        String rEmri = regjistrim ? vlera(f, "emri") : "", rMbiemri = regjistrim ? vlera(f, "mbiemri") : "";
        String rTel = regjistrim ? vlera(f, "telefoni") : "", rEmail = regjistrim ? vlera(f, "email") : "";
        String rUser = regjistrim ? vlera(f, "username") : "";
        sb.append("<div class=\"pane\" id=\"paneReg\"").append(regjistrim ? "" : " hidden").append(">");
        sb.append("<h2>Krijoni llogari të re</h2><p class=\"sub-t\">Regjistrimi krijon një llogari me rol <b>Pacient</b> dhe zgjat më pak se një minutë.</p>")
          .append("<form method=\"post\" action=\"/register\">")
          .append("<div class=\"f2\">")
          .append(fusha("Emri", "id", "name=\"emri\" value=\"" + rEmri + "\" autocomplete=\"given-name\" required"))
          .append(fusha("Mbiemri", "id", "name=\"mbiemri\" value=\"" + rMbiemri + "\" autocomplete=\"family-name\" required"))
          .append("</div><div class=\"f2\">")
          .append(fusha("Telefoni", "phone", "name=\"telefoni\" value=\"" + rTel + "\" placeholder=\"p.sh. 044 123 456\" autocomplete=\"tel\" required"))
          .append(fusha("Email (opsional)", "mail", "type=\"email\" name=\"email\" value=\"" + rEmail + "\" autocomplete=\"email\""))
          .append("</div>")
          .append(fusha("Username (min. 3 karaktere)", "user", "name=\"username\" value=\"" + rUser + "\" autocomplete=\"username\" required"))
          .append("<div class=\"pwrow\"><label>Fjalëkalimi (min. 8 karaktere)</label><span class=\"cnt\" id=\"passCount\">0 / 8 karaktere</span></div>")
          .append(fushaFjalekalimi("regPass", "autocomplete=\"new-password\" minlength=\"8\""))
          .append("<button class=\"btn btn-p btn-full\" type=\"submit\">Krijo llogari të re</button></form>")
          .append("<p class=\"switch\">Ke tashmë llogari? <button type=\"button\" class=\"lnk\" data-tab=\"login\">Kyçu këtu</button></p>");
        sb.append("</div>");

        sb.append("</div></div></div>").append(JS).append("</body></html>");
        return sb.toString();
    }

    /** Faqja kryesore pas kyçjes. */
    private static String faqjaDashboard(Perdoruesi u, String[] flash, Map<String, String> q) {
        boolean eshtePacient = u.getRoli() == RoliPerdoruesit.PACIENT;
        StringBuilder sb = new StringBuilder();
        sb.append(banner(flash));

        // ---------- Hero + statistikat ----------
        List<Termini> teMiat = eshtePacient ? menaxheri.listoSipasPacientit(u.getPacientiId()) : menaxheri.listoTeGjitha();
        List<Termini> fshiraStat = eshtePacient ? menaxheri.getTerminetEFshiraPerPacient(u.getPacientiId()) : menaxheri.getTerminetEFshira();
        int aktive = 0, anuluara = 0;
        for (Termini t : teMiat) {
            if (t.getStatusi() == StatusiTerminit.REZERVUAR) aktive++;
            if (t.getStatusi() == StatusiTerminit.ANULUAR) anuluara++;
        }
        // Totali në euro: shuma e çmimeve të termineve aktive (recepsionisti: të gjitha; pacienti: vetëm të vetat)
        double totaliEuro = menaxheri.llogaritTotalinEuro(teMiat);
        sb.append("<div class=\"hero\"><div class=\"txt\"><h2>Mirë se vini, ").append(esc(u.getEmriPlote())).append("</h2><p>")
          .append(eshtePacient ? "Menaxhoni terminet tuaja: rezervoni online, ri-planifikoni ose fshini ato."
                               : "Menaxhoni terminet e klinikës: rezervime, anulime, ri-planifikime dhe fshirje.")
          .append("</p></div></div>");
        sb.append("<div class=\"stats\">")
          .append(stat("i1", "✅", aktive, eshtePacient ? "Terminet e mia aktive" : "Terminet aktive"))
          .append(stat("i2", "⏸️", anuluara, "Terminet e anuluara"))
          .append(stat("i3", "🗑️", fshiraStat.size(), "Terminet e fshira"))
          .append(stat("i4", "🦷", menaxheri.getDentistet().size(), "Dentistët"))
          .append(statTekst("i5", "💶", formatoEuro(totaliEuro), eshtePacient ? "Totali im (€) - terminet aktive" : "Totali (€) - terminet aktive"))
          .append("</div>");

        sb.append("<div class=\"grid\">");
        // ---------- Rezervo termin ----------
        sb.append("<div class=\"card\"><h2>Rezervo termin</h2><form method=\"post\" action=\"/rezervo\">");
        if (eshtePacient) {
            Pacienti v = menaxheri.gjejPacient(u.getPacientiId());
            sb.append("<label>Pacienti</label><input value=\"").append(esc(v == null ? u.getEmriPlote() : v.getEmriPlote()))
              .append("\" disabled><p class=\"muted\">Rezervimi juaj bëhet online.</p>");
        } else {
            sb.append("<label>Pacienti</label><select name=\"pacienti\">");
            for (Pacienti p : menaxheri.getPacientet()) {
                sb.append("<option value=\"").append(p.getId()).append("\">").append(esc(p.getKodiUnik())).append(" · ").append(esc(p.getEmriPlote()))
                  .append(" (").append(esc(p.getTelefoni())).append(")</option>");
            }
            sb.append("</select>");
        }
        sb.append("<label>Dentisti</label><select name=\"dentisti\">").append(opsionetDentisteve(null)).append("</select>");
        sb.append("<label>Shërbimi</label><select name=\"sherbimi\" id=\"sherbimiSel\">");
        for (Sherbimi s : menaxheri.getSherbimet()) {
            // data-* atributet i lexon JavaScript-i për parapamjen e çmimit dhe të përshkrimit
            sb.append("<option value=\"").append(s.getId()).append("\" data-cmimi=\"").append(esc(s.getCmimiFormatuar()))
              .append("\" data-minuta=\"").append(s.getKohezgjatjaMinuta())
              .append("\" data-pershkrimi=\"").append(esc(s.getPershkrimi())).append("\">")
              .append(esc(s.getEmri())).append(" — ").append(esc(s.getCmimiFormatuar()))
              .append(" (").append(s.getKohezgjatjaMinuta()).append(" min)</option>");
        }
        sb.append("</select>");
        // Parapamja live e shërbimit të zgjedhur
        sb.append("<div class=\"preview\" id=\"parapamja\"><div class=\"row\">")
          .append("<span class=\"chip pr\">Çmimi: <span id=\"ppCmimi\">-</span></span>")
          .append("<span class=\"chip\">Kohëzgjatja: <span id=\"ppKohe\">-</span></span></div>")
          .append("<div class=\"pd\"><b>Çfarë përfshin trajtimi:</b> <span id=\"ppPershkrimi\">-</span></div></div>");
        sb.append("<label>Data</label><input type=\"date\" name=\"data\" required>");
        sb.append("<label>Ora e fillimit</label><input type=\"time\" name=\"ora\" required>");
        sb.append("<label>Çfarë duhet rregulluar / Shënim (opsionale)</label>")
          .append("<textarea name=\"shenimi\" maxlength=\"200\" placeholder=\"p.sh. Dhimbje në dhëmballën e djathtë\"></textarea>");
        if (!eshtePacient) {
            sb.append("<label>Mënyra e rezervimit</label><select name=\"menyra\">")
              .append("<option value=\"NE_KLINIKE\">Në klinikë</option><option value=\"ONLINE\">Online</option></select>");
        }
        sb.append("<button class=\"btn btn-p\" type=\"submit\">Rezervo</button></form></div>");

        // ---------- Oraret e lira ----------
        sb.append("<div class=\"card\" id=\"oraret\"><h2>Shiko oraret e lira</h2><form method=\"get\" action=\"/oraret\">");
        String dZgjedhur = q.get("dentisti");
        sb.append("<label>Dentisti</label><select name=\"dentisti\">").append(opsionetDentisteve(dZgjedhur)).append("</select>");
        sb.append("<label>Shërbimi</label><select name=\"sherbimi\">");
        for (Sherbimi s : menaxheri.getSherbimet()) {
            String sel = String.valueOf(s.getId()).equals(q.get("sherbimi")) ? " selected" : "";
            sb.append("<option value=\"").append(s.getId()).append("\"").append(sel).append(">").append(esc(s.getEmri()))
              .append(" — ").append(esc(s.getCmimiFormatuar())).append(" (").append(s.getKohezgjatjaMinuta()).append(" min)</option>");
        }
        sb.append("</select><label>Data</label><input type=\"date\" name=\"data\" value=\"").append(vlera(q, "data")).append("\" required>");
        sb.append("<button class=\"btn btn-p\" type=\"submit\">Shfaq oraret</button></form>");
        sb.append(rezultatiOrareve(q));
        sb.append("</div></div>");

        // ---------- Çmimorja e shërbimeve ----------
        sb.append("<div class=\"card\" id=\"cmimorja\"><h2>💶 Çmimorja e shërbimeve</h2><div style=\"overflow-x:auto\">")
          .append("<table><tr><th>Kodi</th><th>Shërbimi</th><th>Çfarë përfshin</th><th>Kohëzgjatja</th><th>Çmimi (€)</th></tr>");
        for (Sherbimi s : menaxheri.getSherbimet()) {
            sb.append("<tr><td><span class=\"kodi\">").append(esc(s.getKodiUnik())).append("</span></td><td><b>")
              .append(esc(s.getEmri())).append("</b></td><td>").append(esc(s.getPershkrimi()))
              .append("</td><td>").append(s.getKohezgjatjaMinuta()).append(" min</td><td class=\"cmim\">")
              .append(esc(s.getCmimiFormatuar())).append("</td></tr>");
        }
        sb.append("</table></div></div>");

        // ---------- Lista e termineve (me kërkim dhe filtër) ----------
        List<Termini> burimi = eshtePacient ? menaxheri.listoSipasPacientit(u.getPacientiId()) : menaxheri.listoTeGjitha();
        String fjalaK = q.get("k") == null ? "" : q.get("k").trim();
        String stK = q.get("st") == null ? "" : q.get("st");
        StatusiTerminit filtriStatusit = "REZERVUAR".equals(stK) ? StatusiTerminit.REZERVUAR
                : "ANULUAR".equals(stK) ? StatusiTerminit.ANULUAR : null;
        // Kërkimi bëhet te MenaxheriTermineve (kodi unik, pacienti, dentisti, shërbimi, shënimi) + filtri i statusit
        List<Termini> lista = menaxheri.kerkoNeListe(burimi, fjalaK, filtriStatusit);
        sb.append("<div class=\"card\" id=\"lista\"><h2>").append(eshtePacient ? "Terminet e mia" : "Lista e termineve").append("</h2>");
        sb.append("<form class=\"filtri\" method=\"get\" action=\"/dashboard#lista\">")
          .append("<div><label>Kërko (kodi, pacienti, dentisti, shërbimi)</label><input type=\"search\" name=\"k\" value=\"")
          .append(esc(fjalaK)).append("\" placeholder=\"p.sh. TRM-2026-0001 ose Besa\"></div>")
          .append("<div><label>Statusi</label><select name=\"st\">")
          .append("<option value=\"\"").append(stK.isEmpty() ? " selected" : "").append(">Të gjitha</option>")
          .append("<option value=\"REZERVUAR\"").append("REZERVUAR".equals(stK) ? " selected" : "").append(">I rezervuar</option>")
          .append("<option value=\"ANULUAR\"").append("ANULUAR".equals(stK) ? " selected" : "").append(">I anuluar</option>")
          .append("</select></div><button class=\"btn btn-p\" type=\"submit\">Kërko</button>")
          .append("<a class=\"btn btn-reset\" href=\"/dashboard#lista\">Pastro</a></form>");
        if (lista.isEmpty()) {
            sb.append("<p class=\"muted\">").append(burimi.isEmpty() ? "Nuk ka termine për t'u shfaqur." : "Asnjë termin nuk përputhet me kërkimin.").append("</p>");
        } else {
            sb.append("<div style=\"overflow-x:auto\"><table><tr><th>Kodi unik</th><th>Data</th><th>Ora</th><th>Pacienti</th><th>Dentisti</th>")
              .append("<th>Shërbimi</th><th>Çmimi (€)</th><th>Mënyra</th><th>Statusi</th><th>Veprimet</th></tr>");
            for (Termini t : lista) {
                sb.append("<tr><td><span class=\"kodi\">").append(esc(t.getKodiUnik())).append("</span></td><td>")
                  .append(t.getData().format(Termini.FORMATI_DATES))
                  .append("</td><td>").append(t.getOraFillimit()).append("-").append(t.getOraMbarimit())
                  .append("</td><td>").append(esc(t.getPacienti().getEmriPlote()))
                  .append("<span class=\"sub\"><span class=\"kodi k-sm\">").append(esc(t.getPacienti().getKodiUnik())).append("</span></span>")
                  .append("</td><td>").append(esc(t.getDentisti().getEmriPlote()))
                  .append("<span class=\"sub\"><span class=\"kodi k-sm\">").append(esc(t.getDentisti().getKodiUnik())).append("</span></span>")
                  .append("</td><td>").append(esc(t.getSherbimi().getEmri()));
                if (!t.getShenimi().isEmpty()) {
                    sb.append("<span class=\"shenim\">Shënim: ").append(esc(t.getShenimi())).append("</span>");
                }
                sb.append("</td><td class=\"cmim\">").append(esc(t.getSherbimi().getCmimiFormatuar()))
                  .append("</td><td>").append(esc(t.getMenyraRezervimit().getEtiketa()))
                  .append("</td><td><span class=\"pill s-").append(t.getStatusi().name()).append("\">")
                  .append(esc(etiketaStatusit(t.getStatusi()))).append("</span></td><td>");
                if (t.eshteAktiv()) {
                    // Butoni Anulo: dërgon POST me ID-në e terminit
                    sb.append("<form method=\"post\" action=\"/anulo\" style=\"display:inline\" onsubmit=\"return confirm('A jeni i sigurt që doni ta anuloni këtë termin?')\">")
                      .append("<input type=\"hidden\" name=\"id\" value=\"").append(t.getId()).append("\">")
                      .append("<button class=\"btn btn-d\" type=\"submit\">Anulo</button></form> ");
                    // Ri-planifiko: formular i vogël me datë dhe orë të re
                    sb.append("<details><summary>Ri-planifiko</summary><form method=\"post\" action=\"/zhvendos\" class=\"inline\">")
                      .append("<input type=\"hidden\" name=\"id\" value=\"").append(t.getId()).append("\">")
                      .append("<input type=\"date\" name=\"data\" required><input type=\"time\" name=\"ora\" required>")
                      .append("<button class=\"btn btn-s\" type=\"submit\">Ruaj</button></form></details> ");
                }
                // Butoni Fshi: shfaqet për çdo rresht; pas fshirjes rreshti zhduket nga lista kryesore
                sb.append("<form method=\"post\" action=\"/fshi\" style=\"display:inline\" onsubmit=\"return confirm('A jeni i sigurt që doni ta fshini këtë termin?')\">")
                  .append("<input type=\"hidden\" name=\"id\" value=\"").append(t.getId()).append("\">")
                  .append("<button class=\"btn btn-fshi\" type=\"submit\">Fshi</button></form>");
                sb.append("</td></tr>");
            }
            // Fundi i tabelës: totali në euro i termineve aktive të shfaqura
            sb.append("<tfoot><tr><td colspan=\"6\">Totali i termineve aktive të shfaqura</td><td class=\"cmim\">")
              .append(esc(formatoEuro(menaxheri.llogaritTotalinEuro(lista)))).append("</td><td colspan=\"3\"></td></tr></tfoot>");
            sb.append("</table></div>");
        }
        sb.append("</div>");

        // ---------- Terminet e fshira ----------
        // Recepsionisti sheh të gjitha terminet e fshira; pacienti vetëm të vetat.
        List<Termini> fshira = eshtePacient ? menaxheri.getTerminetEFshiraPerPacient(u.getPacientiId())
                                            : menaxheri.getTerminetEFshira();
        sb.append("<div class=\"card card-fshira\" id=\"fshira\"><h2>🗑️ Terminet e fshira</h2>");
        if (fshira.isEmpty()) {
            sb.append("<p class=\"muted\">Nuk ka termine të fshira.</p>");
        } else {
            sb.append("<div style=\"overflow-x:auto\"><table><tr><th>Kodi unik</th><th>Data &amp; Orari</th><th>Pacienti</th><th>Dentisti</th>")
              .append("<th>Shërbimi</th><th>Çmimi (€)</th><th>Statusi</th></tr>");
            for (Termini t : fshira) {
                sb.append("<tr><td><span class=\"kodi\">").append(esc(t.getKodiUnik())).append("</span></td><td>")
                  .append(t.getData().format(Termini.FORMATI_DATES))
                  .append(" ").append(t.getOraFillimit()).append("-").append(t.getOraMbarimit())
                  .append("</td><td>").append(esc(t.getPacienti().getEmriPlote()))
                  .append("</td><td>").append(esc(t.getDentisti().getEmriPlote()))
                  .append("</td><td>").append(esc(t.getSherbimi().getEmri()));
                if (!t.getShenimi().isEmpty()) {
                    sb.append("<span class=\"shenim\">Shënim: ").append(esc(t.getShenimi())).append("</span>");
                }
                sb.append("</td><td class=\"cmim\">").append(esc(t.getSherbimi().getCmimiFormatuar()))
                  .append("</td><td><span class=\"pill s-FSHIRE\">").append(esc(t.getStatusi().getEtiketa())).append("</span></td></tr>");
            }
            sb.append("</table></div>");
        }
        sb.append("</div>");
        return korniza("Paneli", u, sb.toString());
    }

    /** Çmimi në euro me dy shifra pas presjes, p.sh. "85.00 €" (Locale.US që të ketë gjithmonë pikë dhjetore). */
    private static String formatoEuro(double shuma) {
        return String.format(java.util.Locale.US, "%.2f €", shuma);
    }

    /** Kartë statistikash me vlerë tekstuale (p.sh. totali në euro). */
    private static String statTekst(String klasaIkones, String ikona, String vlera, String etiketa) {
        return "<div class=\"stat\"><div class=\"ico " + klasaIkones + "\">" + ikona + "</div><div><div class=\"num\">" + esc(vlera)
                + "</div><div class=\"lbl\">" + esc(etiketa) + "</div></div></div>";
    }

    /** Një kartë statistikash (ikonë, numër, etiketë). */
    private static String stat(String klasaIkones, String ikona, int numri, String etiketa) {
        return "<div class=\"stat\"><div class=\"ico " + klasaIkones + "\">" + ikona + "</div><div><div class=\"num\">" + numri
                + "</div><div class=\"lbl\">" + esc(etiketa) + "</div></div></div>";
    }

    /** Etiketa e statusit në web: "I rezervuar", "I anuluar", "I fshirë" (konsola përdor etiketat e enum-it). */
    private static String etiketaStatusit(StatusiTerminit st) {
        switch (st) {
            case REZERVUAR: return "I rezervuar";
            case ANULUAR: return "I anuluar";
            case FSHIRE: return "I fshirë";
            default: return st.getEtiketa();
        }
    }

    private static String opsionetDentisteve(String zgjedhur) {
        StringBuilder sb = new StringBuilder();
        for (Dentisti d : menaxheri.getDentistet()) {
            String sel = String.valueOf(d.getId()).equals(zgjedhur) ? " selected" : "";
            sb.append("<option value=\"").append(d.getId()).append("\"").append(sel).append(">").append(esc(d.getEmriPlote()))
              .append(" - ").append(esc(d.getNderrimi().toString())).append("</option>");
        }
        return sb.toString();
    }

    /** Llogarit dhe shfaq oraret e lira kur formulari "Shiko oraret e lira" është dërguar. */
    private static String rezultatiOrareve(Map<String, String> q) {
        if (!q.containsKey("data")) return "";
        Dentisti d = menaxheri.gjejDentist(neInt(q.get("dentisti")));
        Sherbimi s = menaxheri.gjejSherbim(neInt(q.get("sherbimi")));
        LocalDate data = neDate(q.get("data"));
        if (d == null || s == null || data == null) return "<div class=\"banner gabim\">Zgjidhni dentistin, shërbimin dhe një datë të vlefshme.</div>";
        List<LocalTime> lira = menaxheri.oraTeLira(d, s, data);   // përdor të njëjtat rregulla si rezervimi
        StringBuilder sb = new StringBuilder();
        sb.append("<p style=\"margin-top:14px\"><b>").append(esc(d.getEmriPlote())).append("</b>, ")
          .append(esc(s.getEmri())).append(", ").append(data.format(Termini.FORMATI_DATES)).append("</p>");
        if (lira.isEmpty()) {
            sb.append("<p class=\"muted\">Nuk ka orë të lira për këtë dentist në këtë datë (ose dita/data nuk lejohet).</p>");
        } else {
            sb.append("<div class=\"slots\">");
            for (LocalTime o : lira) sb.append("<span class=\"slot\">").append(o).append("</span>");
            sb.append("</div>");
        }
        return sb.toString();
    }
}
