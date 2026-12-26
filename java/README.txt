KLINIKA DENTARE - MODULI "CAKTIMI I TERMINEVE"
===============================================
Student : Edonis Rabushaj
Kolegji : AAB - Programim dhe Multimedia, Semestri III
Lënda   : Advanced Programming OOP
Profesorja: Teuta Sahatqija
Viti akademik: 2026/2027

PËRSHKRIM
---------
Aplikacion me menu në konsolë (Java e pastër, pa biblioteka të jashtme) për
menaxhimin dhe caktimin e termineve në një klinikë dentare.
Rregullat: dy ndërrime (paradite 08:00-14:00, pasdite 14:00-20:00), e hënë-e shtunë
(e diela pushim), pa mbivendosje për dentistin dhe pacientin, të dhëna të detyrueshme,
pa rezervim në datë të kaluar, anulim që e liron orarin.

KËRKESAT
--------
Java JDK 11 ose më i ri (testuar me JDK 21). Kontrolloni me:   javac -version

STRUKTURA E DOSJES
------------------
  .vscode/   settings.json, launch.json, extensions.json (konfigurimi për VS Code)
  src/       të gjithë skedarët .java (pa paketa, pa biblioteka të jashtme)
  assets/    klinika-hero.png, dentist-team.png (fotot e versionit web)
  README.txt ky skedar

SKEDARËT (në dosjen src/)
-------------------------
Nderrimi.java, StatusiTerminit.java, MenyraRezervimit.java   (enum)
Pacienti.java, Dentisti.java, Sherbimi.java, Termini.java    (klasat e domenit)
RoliPerdoruesit.java, Perdoruesi.java                        (llogaritë: roli dhe përdoruesi)
RezultatiAutentikimit.java, MenaxheriPerdoruesve.java        (regjistrimi dhe kyçja / Login)
RezultatiVeprimit.java                                       (rezultati i veprimeve)
MenaxheriTermineve.java                                      (logjika e biznesit)
KlinikaDentareApp.java                                       (menuja interaktive)
TestKlinikaDentare.java                                      (11 teste automatike)
KlinikaWebApp.java                                           (versioni WEB: http://localhost:8080)


SI TË HAPET DHE TË NISET NË VS CODE (rekomandohet)
--------------------------------------------------
1) Instaloni Java JDK 11+ dhe VS Code, pastaj në VS Code instaloni
   "Extension Pack for Java" (vscjava.vscode-java-pack).
2) Zbërtheni arkivën KlinikaDentare_Terminet_Java.zip në një dosje.
3) VS Code -> File -> Open Folder... -> zgjidhni dosjen e zbërthyer (ajo që përmban src/ dhe .vscode/).
   Mos hapni vetëm dosjen src/. Nëse VS Code pyet "Trust the authors", zgjidhni Yes.
   Prisni sa të mbarojë ngarkimi i Java (poshtë djathtas: "Java: Ready").
4) Nisja e aplikacionit: hapni src/KlinikaDentareApp.java dhe shtypni butonin "Run" (trekëndëshi)
   mbi metodën main, ose shtypni F5 dhe zgjidhni "Klinika Dentare (Aplikacioni)".
   Menuja shfaqet në terminalin e integruar poshtë; shkruani zgjedhjet aty dhe shtypni Enter.
5) Testet automatike: hapni src/TestKlinikaDentare.java dhe shtypni "Run" mbi main,
   ose F5 dhe zgjidhni "Testet Automatike". Duhet të shfaqet "11 nga 11 teste kaluan".
Dosja .vscode/ përmban settings.json (src si dosje burimore, classes si dosje dalëse, UTF-8)
dhe launch.json (tri konfigurimet e nisjes: konsola, testet, web). Nuk duhet ndryshuar asgjë.
Nëse shkronjat shqipe (ë, ç) shfaqen gabim, konfigurimet e nisjes tashmë përdorin UTF-8;
në Windows mund të ekzekutoni në terminal "chcp 65001".

KOMPILIMI NË TERMINAL (alternativë)
-----------------------------------
Nga dosja që përmban dosjen src/:

  Linux / macOS:
    mkdir -p classes
    javac -encoding UTF-8 -d classes src/*.java

  Windows (Command Prompt):
    mkdir classes
    javac -encoding UTF-8 -d classes src\*.java

NISJA E PROGRAMIT
-----------------
    java -cp classes KlinikaDentareApp

Në Windows, nëse shkronjat shqipe (ë, ç) shfaqen gabim, para nisjes ekzekutoni:
    chcp 65001
    java -Dfile.encoding=UTF-8 -cp classes KlinikaDentareApp

Hyrja në sistem (menuja e parë):
  1 Kyçu (Login) | 2 Regjistrohu (Register) | 3 Testet automatike | 0 Dil

LLOGARITË DEMO
  Recepsionist :  username  recepsioni   fjalëkalimi  klinika123   (të gjitha funksionet)
  Pacient      :  username  edonis       fjalëkalimi  pacienti123  (vetëm terminet e veta)
Regjistrimi i ri krijon llogari PACIENT (username min. 3 karaktere, fjalëkalim min. 8 karaktere).

Menuja e recepsionistit pas kyçjes:
  1 Dentistët | 2 Shërbimet | 3 Pacientët | 4 Rezervo termin | 5 Të gjitha terminet
  6 Sipas dentistit | 7 Sipas datës | 8 Oraret e lira | 9 Anulo | 10 Zhvendos
  11 Testet automatike | 13 Fshi termin | 14 Shiko terminet e fshira | 15 Kërko / filtro termine
  12 Çkyçu | 0 Dil
Menuja e pacientit: 1 Dentistët | 2 Shërbimet | 3 Oraret e lira | 4 Rezervo (online)
  5 Terminet e mia | 6 Anulo | 7 Zhvendos | 9 Fshi terminin tim | 10 Terminet e mia të fshira
  11 Kërko / filtro terminet e mia | 8 Çkyçu | 0 Dil
Formati i datës: dd.MM.vvvv (p.sh. 15.12.2026). Formati i orës: HH:mm (p.sh. 09:30).

VERSIONI WEB (http://localhost:8080)
------------------------------------
E njëjta logjikë (MenaxheriTermineve, MenaxheriPerdoruesve) me ndërfaqe në shfletues.
Nga dosja që përmban src/ (në terminalin e VS Code ose Command Prompt):

  1) Kompiloni (vetëm herën e parë ose pas ndryshimeve):
       mkdir classes                         (në Windows; në Linux/macOS: mkdir -p classes)
       javac -encoding UTF-8 -d classes src/*.java

  2) Nisni serverin web:
       java -cp classes KlinikaWebApp

     Në terminal shfaqet:
       Serveri u nis! Hape ne shfletues: http://localhost:8080

  3) Hapni shfletuesin dhe shkruani:   http://localhost:8080

  4) Për ta ndalur serverin: shtypni Ctrl+C në terminal.

Port tjetër (nëse 8080 është i zënë):
       java -cp classes KlinikaWebApp 8081   ->  http://localhost:8081

Në VS Code: F5 -> zgjidhni "Klinika Dentare (Web - localhost:8080)", ose hapni
src/KlinikaWebApp.java dhe shtypni "Run" mbi main; pastaj hapni http://localhost:8080.

Llogaritë e testimit (kyçja pranon username OSE email):
  Recepsionist :  recepsioni  ose  recepsioni@test.com    fjalëkalimi  klinika123
  Pacient      :  edonis      ose  edonis@test.com       fjalëkalimi  pacienti123
Në faqen web të kyçjes nuk shfaqen kredenciale.
Në dashboard: Rezervo termin, Shiko oraret e lira, Lista e termineve me butonat
Anulo, Ri-planifiko dhe Fshi, seksioni "Terminet e fshira", dhe Çkyçu lart djathtas.
Niseni serverin nga dosja që përmban assets/, që fotot të shfaqen.

ÇMIMET, KODET UNIKE, SHËNIMI DHE KËRKIMI (shtesat e fundit)
-----------------------------------------------------------
- Çmimorja: çdo shërbim ka kod unik (SHB-001...), kohëzgjatje, çmim në euro (p.sh. 30.00 €) dhe
  përshkrim (çfarë përfshin trajtimi). Shfaqet te menuja "Shfaq shërbimet" dhe te web si kartë "Çmimorja e shërbimeve".
- Kodet unike: terminet TRM-2026-0001, TRM-2026-0002...; pacientët PAC-001...; dentistët DNT-001...;
  shërbimet SHB-001... (ID-ja numerike mbetet e brendshme dhe përdoret te butonat/menuja).
- Shënimi i vizitës (opsional): gjatë rezervimit shkruani çfarë duhet rregulluar (p.sh. "Dhimbje në dhëmballën e
  djathtë"); shfaqet nën shërbimin te lista.
- Parapamja e çmimit: në web, kur zgjidhni shërbimin shfaqen menjëherë çmimi, kohëzgjatja dhe çfarë përfshin trajtimi.
- Totali (€): shuma e çmimeve të termineve aktive (recepsionisti: të gjitha; pacienti: vetëm të vetat).
- Kërko & Filtro: sipas kodit unik, emrit të pacientit/dentistit/shërbimit dhe statusit (Të gjitha / I rezervuar / I anuluar).
  Web: shiriti mbi tabelën; konsolë: menuja 15 (recepsionist) ose 11 (pacient).
- "Terminet e fshira" tregojnë gjithashtu kodin unik dhe çmimin.

FSHIRJA E TERMINIT
------------------
Fshirja e heq terminin nga lista kryesore dhe e ruan te seksioni "Terminet e fshira"
(statusi "I fshirë"). Orari i terminit të fshirë lirohet menjëherë për rezervime të reja.
Ndryshimi nga anulimi: termini i anuluar mbetet në listë me status "Anuluar".
Recepsionisti sheh të gjitha terminet e fshira; pacienti vetëm të vetat.
Në web: butoni i kuq "Fshi" te çdo rresht i listës; seksioni "Terminet e fshira" është poshtë listës.

TESTET AUTOMATIKE
-----------------
    java -cp classes TestKlinikaDentare
(ose zgjedhja 11 në menu). Duhet të shfaqet: "PËRMBLEDHJE: 11 nga 11 teste kaluan".
Datat e testeve llogariten automatikisht nga e hëna e ardhshme, prandaj datat në
daljen e testeve ndryshojnë sipas ditës kur ekzekutohet programi.
