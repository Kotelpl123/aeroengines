# Aero Engines

Dodatek do Create: Aeronautics z 24 silnikami lotniczymi i rakietowymi wzorowanymi na prawdziwych: ich moc albo ciąg,
zużycie paliwa, temperatury i czas rozruchu pochodzą z danych konkretnych maszyn, a masa też, poza wyjątkami opisanymi niżej.
Silnika nie da się po prostu skraftować: składa się go z części na stole montażowym, w takiej kolejności jak prawdziwy.
Ciężkie silniki przenosi się żurawiem, a każdy trzeba przykręcić, bo inaczej odpadnie. Spaliny można odprowadzić rurami
przez tłumiki, a napęd poprowadzić przez jedną z 7 skrzyń biegów. Silnik trzeba zalać olejem i pilnować wskaźników, bo zamarza, przerywa, dławi się i płonie jak prawdziwy.

Minecraft 1.21.1, NeoForge 21.1.247+, Create 6.0.10+, Sable 2.x. Create Aeronautics (1.3.0+) jest opcjonalne, ale bez niego
nie ma śmigieł. Mod musi być i na serwerze, i u graczy.

## Silniki

Obracające wał (do śmigieł i maszyn Create):

| Silnik | Wzór | Masa | Praca ciągła | Maksimum (dźwignia 15) | W grze | Zasilanie |
|---|---|---|---|---|---|---|
| Bokser | Lycoming O-320 | 122 kg | 112 kW | 119 kW | 256 obr./min, 4480 SU | benzyna lotnicza |
| Rzędowy | de Havilland Gipsy Major | 136 kg | 91 kW | 108 kW | 208 obr./min, 3640 SU | benzyna lotnicza |
| Wankla | Austro Engine AE50R | 27,8 kg | 37,3 kW | 41 kW | 240 obr./min, 1492 SU | benzyna lotnicza + woda |
| Rotacyjny | Le Rhône 9C | 155 kg* | 60 kW | 68,6 kW | 128 obr./min, 2400 SU | benzyna lotnicza |
| Gwiazdowy | Wright R-1820 Cyclone | 595 kg | 746 kW | 895 kW | 140 obr./min, 29 840 SU | benzyna lotnicza |
| Czterorzędowy gwiazdowy | P&W R-4360 Wasp Major | 1755 kg | 1975 kW | 2610 kW | 100 obr./min, 79 000 SU | benzyna lotnicza |
| V12 | Packard V-1650-7 Merlin | 778 kg | 1111 kW | 1283 kW | 144 obr./min, 44 440 SU | benzyna lotnicza + woda |
| Diesla | Junkers Jumo 205E | 570 kg | 412 kW | 515 kW | 144 obr./min, 16 480 SU | nafta lotnicza + woda |
| Elektryczny | Pipistrel E-811 | 22,9 kg* | 49,2 kW | 57,6 kW (90 s) | 236 obr./min, 1968 SU | prąd (FE) + woda |
| Turbośmigłowy | PT6A-34 | 150 kg | 522 kW | 559 kW | 220 obr./min, 20 880 SU | nafta lotnicza |
| Turbowałowy | GE T700-701C | 152 kg* | 1239 kW | 1409 kW | 256 obr./min, 49 560 SU | nafta lotnicza |

Dające ciąg (w grze ×10):

| Silnik | Wzór | Masa | Ciąg | Maksimum | Zasilanie |
|---|---|---|---|---|---|
| Turboodrzutowy | GE J85-21 | 310 kg | 15,6 kN | 22,2 kN (dopalacz) | nafta lotnicza |
| Myśliwski dwuprzepływowy | P&W F119-PW-100 | 2270 kg | 116 kN | 156 kN (dopalacz) | nafta lotnicza |
| Turbowentylatorowy | CFM56-3B | 1966 kg | 90 kN | 98,3 kN | nafta lotnicza |
| Duży turbowentylatorowy | GE90-115B | 8762 kg | 490 kN | 513,9 kN | nafta lotnicza |
| Pulsacyjny | Argus As 014 (V-1) | 170 kg | 2,2 kN w miejscu | 3,53 kN przy 208 m/s | benzyna lotnicza |
| Strumieniowy | Leduc 0.10 | 800 kg* | 15,7 kN przy 222 m/s | zero poniżej 60 m/s | nafta lotnicza |
| Na paliwo stałe | Aerojet 15KS-1000 JATO | 27 kg* | 4,45 kN przez 15 s | 4,9 kN w próżni | ładunek paliwa stałego |
| Mały rakietowy | Rutherford | 35 kg | 24,9 kN | 27,6 kN w próżni | nafta + ciekły tlen |
| Duży rakietowy | Merlin 1D | 790 kg* | 845 kN | 914 kN w próżni | nafta + ciekły tlen |
| Ciężki rakietowy | Rocketdyne F-1 (Saturn V) | 8400 kg | 6770 kN | 7770 kN w próżni | nafta + ciekły tlen |
| Wodorowy | RL10A-5 | 160 kg* | 54,8 kN | 64,7 kN w próżni | ciekły wodór + ciekły tlen |
| Duży wodorowy | RS-25 (prom kosmiczny) | 3177 kg | 1860 kN | 2279 kN w próżni | ciekły wodór + ciekły tlen |
| Jonowy | X3 (Hall, 3 kanały) | 95 kg* | 5,4 N, w grze 5,4 kN | tylko prawie w próżni | prąd (FE) + butla ksenonu |

\* Masa dobrana do wielkości: silnik, który zajmuje wyraźnie mniej miejsca, jest zawsze lżejszy. Prawdziwe egzemplarze ważą:
Le Rhône 121,5 kg, E-811 29,7 kg, T700 207 kg, Leduc około 300 kg, 15KS-1000 z paliwem 62 kg, Merlin 1D 470 kg, RL10A-5 143 kg,
X3 227 kg.

Każdy silnik to jeden blok, ale model wystaje poza niego, a prawdziwe wymiary są zachowane. GE90 ma 3,8 m średnicy i 7 m
długości, F-1 3,7 m średnicy dyszy i 5,6 m długości. Duży silnik potrzebuje więc wolnego miejsca dookoła.

## Montaż

Kliknij **stół montażowy silników** prawym przyciskiem (zajmuje dwa bloki). Pusty stół pyta, który silnik składać, i pokazuje
listę potrzebnych rzeczy. Potem otwiera się warsztat na całe okno: w środku silnik w 3D, z boku to, co teraz zrobić, a na dole
ekwipunek, uchwyty na narzędzia i szuflady.

**Wszystko robisz własną ręką, ruchem myszki.** Nic nie wskakuje na miejsce samo i nie ma przycisku, który zrobi coś za ciebie.
Trzymając lewy przycisk, bierzesz rzecz z szuflady i niesiesz ją nad silnik. W każdym miejscu kolejność jest jak w prawdziwym:

1. **Pierścienie tłokowe** wciskasz trzema ruchami w stronę tłoka, po jednym na rowek.
2. **Uszczelkę** wsuwasz na miejsce, a potem obracasz ręką w kółko, aż jej otwory trafią na swoje miejsca.
3. **Olej**: z oliwiarką w ręce pocierasz miejsce, aż będzie całe naoliwione.
4. **Część**, na przykład tłok, łapiesz na początku strzałki i wsuwasz wzdłuż niej do końca. Na ostatnim kawałku idzie ciężko.
   Jeśli zjedziesz ze strzałki albo puścisz za wcześnie, wypadnie.
5. **Śruby**: każdą wkładasz do jej otworu i wkręcasz palcami, kręcąc myszką dwa kółka w prawo.
6. **Dokręcanie**: z narzędziem na śrubie kręcisz dalej w prawo, aż wskaźnik wejdzie w zielone pole, i puszczasz.

Przycisku nie trzeba puszczać między śrubami: z garścią śrub w ręce idzie się od otworu do otworu.

| Łączenie | Czym | Gdzie |
|---|---|---|
| Wkręt | śrubokręt, wkrętarka udarowa | osłony, przewody, elektronika, ulepszenia |
| Śruba | klucz płaski, klucz dynamometryczny, wkrętarka udarowa | obudowy, osprzęt |
| Szpilka z nakrętką | tylko klucz dynamometryczny | tłoki, cylindry, gorące części |
| Gwint na części | klucz płaski albo dynamometryczny | świece, wtryskiwacze |

- Za lekko: śruba dalej jest luźna. Za mocno: gwint się zrywa, a śruba (albo świeca) przepada.
- Klucz dynamometryczny **klika** przy właściwym momencie. Wkrętarką się nie kręci: trzymasz przycisk, a ona sama puszcza, ale
  trafia tylko mniej więcej.
- Kołnierze z czterema i więcej śrubami dokręca się **na krzyż**; następna śruba ma pomarańczową obwódkę.
- **Rozbieranie** też jest ręczne: narzędziem i prawym przyciskiem luzujesz śrubę w lewo, palcami wykręcasz ją do końca
  i odciągasz, a na koniec wyciągasz część pustą ręką. Poprzedni etap otwiera przycisk „Cofnij etap”.
- **Kamera**: przeciąganie pustego miejsca albo prawy przycisk obraca, kółko przybliża, środkowy przycisk przesuwa. **F** pokazuje
  miejsce, które jest teraz do zrobienia, tak żeby było je widać, a **Home** cały silnik.

Średnia dokładność to **jakość montażu**. 80% daje silnik dokładnie taki jak w katalogu; staranniejszy jest trochę mocniejszy
i trwalszy, partacki słabszy i zużywa się nawet dwa razy szybciej. Silniki składane na stole zużywają się też od samej pracy
(tłokowy po około 20 godzinach pełnej mocy); naprawia je zestaw naprawczy albo remont na stole.

Pracę można w każdej chwili przerwać, a zaczęty silnik czeka na stole. Inny silnik da się zacząć dopiero, gdy ten jest skończony
albo rozebrany do końca. Części i śruby wracają, ściśnięte uszczelki i pierścienie nie. Rozbity stół też wszystko oddaje. Gotowy silnik
da się położyć z powrotem na stole, żeby dołożyć ulepszenia albo go **wyremontować**: rozebrane i złożone na nowo etapy są jak
nowe, ale ze zużytego silnika część elementów nadaje się już tylko do wyrzucenia. Komparator przy stole pokazuje postęp (15 to
gotowy silnik). Silniki z wcześniejszych wersji moda działają dalej.

### Materiały

Wiele części da się zrobić z innego materiału niż zwykle. Każdy coś daje i coś zabiera; dokładne liczby są w opisie przedmiotu,
a silnik pokazuje sumę po przytrzymaniu Shift.

| Materiał | Zalety | Wady |
|---|---|---|
| Aluminium | dużo lżejsze, dobrze oddaje ciepło | mięknie na gorąco, szybciej się zużywa |
| Tytan | lekki i wytrzymały | trzyma ciepło, a ślizgające się części z niego się zacierają |
| Stop niklu | znosi żar, prawie się nie zużywa | cięższy, trzyma ciepło |
| Magnez | najlżejszy metal | miękki, a po przegrzaniu **się pali** |
| Włókno węglowe | najlżejsze ze wszystkich | nie znosi ciepła |
| Ceramika | znosi najwyższe temperatury, lekka | **krucha**: duża moc na zimnym silniku ją kruszy |
| Miedź | najlepiej oddaje ciepło, w rakietach daje moc | ciężka i miękka |

Części, które się obracają albo chodzą w górę i w dół, muszą być z jednego materiału: mieszane rozstrajają silnik i bardzo go
zużywają. Masa liczy się naprawdę: lżejszy silnik jest lżejszy także w pojeździe.

### Ulepszenia

Na gotowy silnik można przykręcić do trzech ulepszeń, każde na cztery wkręty. Pasują tylko tam, gdzie mają sens:

| Ulepszenie | Daje | Kosztuje |
|---|---|---|
| Turbosprężarka | moc, także wysoko | ciepło, zużycie, wolniejsze rozpędzanie |
| Chłodnica powietrza | mniej ciepła, trochę mocy | masę |
| Wtrysk wody | dużo większą moc startową | zużycie |
| Wyczynowy wałek rozrządu | moc | paliwo, zwłaszcza na jałowym |
| Chłodnica oleju | mniej ciepła i zużycia | dłuższe nagrzewanie |
| Zapłon elektroniczny | szybki rozruch, mniej paliwa | prąd na rozruch |
| Sterowanie cyfrowe | mniej paliwa, szybszą reakcję | dłuższy rozruch |
| Chłodzone łopatki | odporność na ciepło | odrobinę mocy i paliwa |
| Dysza z ząbkami | połowę hałasu | trochę ciągu |
| Przedłużenie dyszy | ciąg w próżni | ciąg przy ziemi |
| Wzmocniona turbopompa | ciąg | zużycie |
| Falownik SiC | moc, mniej ciepła | zapas prądu |
| Tłumik drgań | mniej zużycia, wyrównuje mieszane części | masę |
| Filtr powietrza | mniej zużycia | trochę mocy |
| Zestaw odchudzający | mniejszą masę | zużycie |

## Waga, żuraw i przykręcanie

**Do 100 kg** silnik da się wziąć w ręce: elektryczny, na paliwo stałe, Wankla, mały rakietowy i jonowy. Niesiony spowalnia,
tym bardziej, im jest cięższy. **Cięższych nie da się postawić, podnieść ani zdjąć ze stołu ręką**, w trybie kreatywnym też nie.
Leżą na ziemi i nie znikają, aż przyjedzie po nie żuraw. Liczy się prawdziwa masa, więc bokser z lekkich materiałów może
zejść poniżej 100 kg.

### Żuraw do silników

1. Postaw go i kliknij prawym przyciskiem, żeby chwycić uchwyt. Jedzie wtedy obok ciebie.
2. Wskaż celownikiem, gdzie ma sięgnąć hak, i kliknij prawym. Pod celownikiem jest napisane, co zrobi: zdejmie silnik ze stołu,
   położy go na stole, podniesie z ziemi albo opuści w wybrane miejsce, także na pojazd. Sięga na 5,5 bloku.
3. Opuszczony silnik wisi na łańcuchu, dopóki go nie przykręcisz. Potem żuraw puszcza go sam.
4. Skradanie puszcza uchwyt.

Żeby zdjąć przykręcony silnik, wskaż go hakiem, wykręć śruby i kliknij żuraw. Przy stole wystarczy, że żuraw stoi obok: przycisk
„Na żuraw” wiesza na nim gotowy silnik.

### Śruby

Silnik przykręca się do pełnego bloku obok, z każdej strony poza wałem, wlotem i dyszą. Potrzebuje 4 śrub silnikowych, powyżej
100 kg sześciu, a powyżej tony ośmiu.

1. Klikaj silnik śrubami, aż wejdą wszystkie. Po pierwszej widać płytę z otworami; można celować w nią albo w silnik.
2. Dokręć je kluczem płaskim, dynamometrycznym albo wkrętarką udarową (robi dwie naraz). Klucz w jednej ręce i śruby w drugiej
   też działają. W trybie kreatywnym wystarczy jedno kliknięcie kluczem.
3. Wykręca się je tym samym narzędziem przy skradaniu.

**Nieprzykręcony silnik** może tylko leżeć na równym podłożu. Odpada, gdy zacznie pracować, gdy pojazd ruszy szybciej niż 2 m/s
albo się przechyli, a na ścianie po 30 sekundach od ostatniej ruszonej śruby. Spada wtedy naprawdę: rani tych, którzy stoją
pod nim, i niszczy się tym bardziej, im wyżej wisiał.

### Podstawka pod silnik

Stoi na podłodze, wisi na ścianie albo pod sufitem. Najpierw przykręć podstawkę (4 śruby), potem silnik do niej. Póki podstawka
nie jest przykręcona, niczego nie trzyma, a gdy zniknie blok, do którego była przykręcona, spada razem z silnikiem.

Silniki postawione w starszej wersji moda liczą się jako przykręcone i zostają na miejscu.

## Rury wydechowe i tłumiki

Mają je silniki, które kręcą wałem i coś spalają: wszystkie osiem tłokowych, turbośmigłowy i turbowałowy. Odrzutowe i rakietowe
pchają samym wydechem, więc rur do nich nie ma, a elektryczny nic nie spala.

1. Kliknij silnik **rurą wydechową** z boku, od góry, od dołu albo od tyłu. Za długimi silnikami rura sama staje tam, gdzie jest
   na nią miejsce. Od wylotów silnika do rury dorysowuje się kolektor, inny dla każdego silnika i strony.
2. Następne części dokładaj do końca rury. Rura sama skręca i rozgałęzia się. Przy skradaniu łączy się tylko z tym, co klikasz.
3. **Klucz Create** dodaje odnogę po klikniętej stronie albo ją zdejmuje.

| Część | Hałas wydechu | Opór | Co robi |
|---|---|---|---|
| Rura wydechowa | −1% | mały | prowadzi spaliny |
| Tłumik przelotowy | −70% | średni | ucisza, prawie nie zabiera mocy |
| Tłumik komorowy | −90% | duży | ucisza najmocniej |
| Katalizator | −30% | spory | usuwa 90% dymu i trujących spalin |
| Tłumik płomieni | −20% | średni | z rury nie lecą płomienie |
| Wymiennik ciepła spalin | −40% | spory | grzeje to, co na nim stoi |
| Końcówka wydechu | +15% | prawie żaden | rozszerzany koniec |
| Klapka przeciwdeszczowa | −5% | mały | otwiera się, gdy silnik pracuje; deszcz nie wpada do rury |

- **Moc.** Rury stawiają opór, a im mocniejszy silnik, tym więcej na nich traci: bokser z tłumikiem komorowym około 4%, V12 około 11%.
  Dwa wyloty mają cztery razy mniejszy opór niż jeden. Zakręty, rozgałęzienia, deszcz w otwartej rurze i wylot pod wodą
  go zwiększają. Stratę i hałas pokazują gogle.
- **Hałas.** Silnik z tłumikiem słychać z dwa razy mniejszej odległości i brzmi głucho, na biegu jałowym i pod obciążeniem.
  Przelotowy ucisza go mniej więcej o połowę, komorowy około trzy razy. Ciszej też odpala i gaśnie.
  Zawory i przekładnie hałasują dalej, więc nigdy nie milknie. Każdy wylot silnika z osobną rurą potrzebuje swojego tłumika.
- **Zatkane rury** zatrzymują silnik.
- **Kilka silników** może mieć wspólną rurę, ale wtedy każdy traci więcej.
- **Gorące rury parzą** po dotknięciu, gdy silnik pracuje. **Bandaż termiczny** temu zapobiega: kliknij nim rurę, a zdejmiesz go
  nożycami.
- **Spaliny w zamkniętym pomieszczeniu** (do 800 bloków powietrza) zbierają się: najpierw je czuć, potem kręci się w głowie, a na
  końcu trują, ale nie zabijają. Wystarczy wyprowadzić rurę na zewnątrz albo zrobić dziurę w dachu lub ścianie. Pomaga też mikstura
  oddychania pod wodą.
- **Wymiennik ciepła** pod kotłem parowym Create grzeje jak ognisko od 8 kW, jak płomyk od 400 kW i jak płomyk po cieście
  od 800 kW. Spaliny niosą mniej więcej tyle ciepła, ile silnik daje mocy, a trochę także bez obciążenia.

Przepisy pokazuje JEI. Na rurach nic nie da się powiesić ani przykręcić.

## Obsługa

1. **Olej**: silnik zdjęty ze stołu jest pusty. Kliknij go kanistrem oleju. Szczegóły są niżej.
2. **Paliwo**: rura, wiadro albo zbiornik stojący przy silniku (silnik sam z niego ciągnie). Chłodzone cieczą potrzebują
   też wody, a rakiety ciekłego tlenu. Wiadro wody można wlać także wtedy, gdy zmieści się tylko część, reszta się wylewa. Paliwa
   szkoda, więc wiadro wchodzi tylko całe.
3. **Sygnał redstone to dźwignia mocy** (na przykład dźwignia przepustnicy z Aeronautics):
   0 wyłącza, 1 uruchamia i trzyma bieg jałowy, a każdy następny stopień mocniej wkręca silnik na obroty. 14 to pełna moc
   ciągła, 15 to moc startowa albo dopalacz. Rakiety, silnik pulsacyjny, strumieniowy i jonowy nie mają ani jednego, ani
   drugiego, więc pełny ciąg dają dopiero przy 15.
   Dźwignia, pył albo zasilony blok może dotykać silnika w dowolnym miejscu na całej jego długości. Liczy się najsilniejszy
   sygnał. Gdy żaden nie dochodzi, gogle piszą „Brak sygnału redstone”.
4. **Rozruch** trwa od około sekundy (rakiety) do około 34 s do pełnej mocy (GE90) i zużywa ładunek rozrusznika.
   Doładowuje go FE (50 000 na pełny ładunek), akumulator obok albo nabój rozruchowy (+50%).
5. **Gogle inżyniera** pokazują stan, temperaturę, olej, moc, zużycie, powód zatrzymania i to, co trzeba teraz zrobić.
   To samo bez gogli pokazuje tablica przyrządów.

Silniki wałowe obracają zwykłą sieć Create. Kierunek zmienia się u góry albo u dołu silnika (gdy stoi pionowo:
od północy albo południa), tak jak w silniku kreatywnym; domyślny jest taki, że zwykłe śmigło Aeronautics z przodu ciągnie statek do przodu.

Z przodu każdego silnika wałowego wystaje **wał z Create**, osadzony w mosiężnym gnieździe. Kręci się razem z wałem, kołem zębatym
albo śmigłem, które przed nim postawisz, więc wygląda to jak jeden ciągły wał. Rysuje się teksturą samego Create,
więc paczka zasobów, która zmienia wały, zmieni i ten. Silnik w ręce i na żurawiu ma puste gniazdo.

### Olej

Potrzebują go wszystkie silniki tłokowe i turbiny. Mieści się w nich od 3 l (Wankla) do 110 l (Wasp Major), a kanister ma 20 l.

- **Wlewanie**: kliknij wyłączony silnik kanistrem oleju.
- **Sprawdzanie**: kliknij wyłączony silnik pustą ręką, a bagnet pokaże poziom i kolor oleju.
- **Wymiana**: czarny olej spuść pustym kanistrem i wlej świeży. Zużyty pali się w piecu, a z dwoma węglami drzewnymi
  i papierem znów jest dobry.

Olej ubywa podczas pracy (bokser zużywa cały w około półtorej godziny pełnej mocy) i starzeje się w około 2,5 godziny. Zużyty
silnik bierze go do czterech razy więcej. Zimny jest gęsty, więc ciśnienie po rozruchu rośnie powoli. Bez ciśnienia silnik
pracuje jeszcze kilka sekund na tym, co zostało na łożyskach, a potem się zaciera. Bokser lecący do góry nogami
też traci olej z pompy.

Kanister robi się z żelaznych blach i samorodka, a olej wyciska się z 8 nasion.

### Tablica przyrządów

Sześć zegarów ze wskazówkami, inny zestaw dla każdego rodzaju silnika: obroty, ładowanie, ciśnienie i temperatura oleju,
głowice, spaliny, ciąg, prąd, paliwo. Zielone pole znaczy, że jest dobrze, żółte, że tylko na chwilę, a czerwone, że silnik się niszczy.

1. Kliknij tablicą silnik, żeby podłączyć przewody, i powieś ją do 32 bloków dalej: na ścianie, podłodze albo suficie, także
   na pojeździe. Bez tego sama znajdzie najbliższy silnik.
2. Lewy przełącznik to **kran paliwa**, prawy to **grzanie gaźnika**.
3. Lampki ostrzegają o pożarze, oleju, temperaturze i uszkodzeniu. Świecą, gdy silnik ma prąd w rozruszniku albo akumulatorze.
   Komparator daje wtedy sygnał 15, więc da się podłączyć dzwonek.

### Silniki, które działają inaczej

- **Elektryczny** bierze prąd z sieci FE albo z **akumulatora lotniczego**, który go dotyka. Akumulator mieści 4 000 000 FE
  (11 kWh) i przy pełnej mocy ciągłej starcza na około 12 minut. Akumulatory stojące obok siebie dzielą się prądem,
  a zdjęty akumulator zachowuje ładunek. Wyłączony silnik elektryczny, którego wał kręci coś innego, działa jak prądnica.
- **Rotacyjny** kręci się cały razem z cylindrami, więc chłodzi się sam także na postoju.
- **Pulsacyjny** ma zawory, które wypalają się po około godzinie pracy. Naprawia go zestaw naprawczy.
- **Strumieniowy** nie ma żadnych wirników. Zapala dopiero przy 60 m/s, więc trzeba go rozpędzić czymś innym.
- **Na paliwo stałe** odpala go każdy sygnał i nic go już nie zgasi przez 15 s. Potem trzeba włożyć nowy ładunek
  (prawym przyciskiem). Nowy silnik jest pusty. Po załadowaniu czeka, aż sygnał spadnie do 0.
- **F-1** nie ma regulacji: albo pełny ciąg, albo nic.
- **Jonowy** działa dopiero tam, gdzie prawie nie ma powietrza: w zwykłym świecie i w Endzie powyżej budowli, od około
  y 314 i y 252. Bierze 510 FE na tick, a butla ksenonu starcza na godzinę. Prawdziwy pcha z siłą, z jaką ciąży kartka
  papieru, więc ma osobny mnożnik.

### Co może pójść źle

- **Przegrzanie.** Silniki tłokowe chłodzi pęd powietrza. Na postoju z pełną mocą gwiazdowe i V12 przegrzeją się po kilku
  minutach. Zabudowany ze wszystkich boków silnik chłodzi się gorzej. Chłodzony cieczą bez wody się gotuje.
- **Duża moc na zimno** zużywa silnik tłokowy. Poczekaj na małej mocy: 15-45 s, a diesel ponad minutę.
- **Za duże obciążenie wału** dławi silnik. Zmniejsz obciążenie, ustaw dźwignię na 0 i uruchom go od nowa.
- **Wysokość** odbiera moc. V12 ze sprężarką trzyma ją najdłużej, a rakietom rzadkie powietrze pomaga.
- **Zatkany wlot lub wylot** zatrzymuje silniki odrzutowe i rakietowe. Turbowałowy potrzebuje wolnego wylotu do rozruchu.
  Tłokowe i turbośmigłowy mogą stać tyłem do ściany.
- **Zatkane rury wydechowe** zatrzymują też tłokowe i turbośmigłowe.
- **Oblodzenie gaźnika.** W wilgotnym powietrzu, najszybciej przy kilku stopniach powyżej zera, gaźnik wolno pracującego
  silnika zarasta lodem, aż silnik zgaśnie. Grzanie gaźnika (skradanie i pusta ręka albo przełącznik na tablicy) topi lód
  w kilkanaście sekund, ale zabiera 8% mocy. Gaźnik mają bokser, rzędowy, rotacyjny, gwiazdowy i Wankla.
- **Zakopcone świece.** Po kilku minutach biegu jałowego silnik zaczyna przerywać. Kilkanaście sekund dużej mocy je czyści.
- **Gaźnik do góry nogami** nie podaje paliwa, więc silnik po chwili słabnie i przerywa.
- **Za szybkie stygnięcie.** W długim nurkowaniu bez gazu głowice chłodzone powietrzem pękają. Zostaw trochę mocy. Gorącą
  turbinę przed zgaszeniem ostudź na biegu jałowym.
- **Pompaż sprężarki.** Odrzutowiec lecący bokiem, bardzo wysoko albo zużyty i nagle wkręcony na pełną moc strzela
  ogniem, traci ciąg, a po kilku strzałach gaśnie. Zmniejsz moc.
- **Ptaki i śmieci.** Co wpadnie do wlotu odrzutowca, przelatuje przez silnik i go niszczy: leżące rzeczy trochę, kura mocno.
  Małemu silnikowi szkodzi to bardziej niż dużemu.
- **Kurz.** Piasek, pył i popiół przy ziemi szybciej zużywają silnik. Filtr powietrza zatrzymuje większość.
- **Pożar.** Silnik bardzo zużyty, przegrzany albo zniszczony może się zapalić. Zakręć paliwo i gaś go **gaśnicą** (przytrzymaj
  prawy przycisk) albo wiadrem wody. Gaśnica gasi też ludzi i zwykły ogień.
- **Wydech** odrzutowych i rakietowych parzy i odpycha, a wlot wciąga. Spaliny pozostałych trują w zamkniętych pomieszczeniach.

Zużycie zostaje w przedmiocie po zdjęciu bloku. Zestaw naprawczy przywraca 50% stanu.

## Skrzynie biegów

Skrzynia zmienia obroty na moment i odwrotnie. Stawia się ją między silnikiem a śmigłem albo maszyną, wejściem do silnika.
Składa się ją na stole montażowym tak jak silnik, od wałków po obudowę, a gotowa jest sucha: trzeba nalać oleju.
Waży mniej niż 100 kg, więc nie potrzebuje żurawia ani śrub.

| Skrzynia | Wzór | Masa | Przełożenia | Moment | Straty |
|---|---|---|---|---|---|
| Ręczna | Getrag 265 | 43 kg | 3,83 / 2,20 / 1,40 / 1 / 0,81, wsteczny 3,46 | 65 kN·m | 3% |
| Sekwencyjna kłowa | Hewland NLT | 48 kg | 2,92 / 2,12 / 1,65 / 1,35 / 1,14 / 1, wsteczny 2,92 | 90 kN·m | 2% |
| Automatyczna | ZF 6HP26 | 89 kg | 4,17 / 2,34 / 1,52 / 1,14 / 0,87 / 0,69, wsteczny 3,40 | 75 kN·m | 5,5% |
| Bezstopniowa CVT | Jatco JF011E | 75 kg | od 2,35 do 0,39 płynnie, wsteczny 1,75 | 16 kN·m | 10% |
| Reduktor planetarny | P&W R-2800 | 58 kg | 1,5 / 2 / 3 / 4 / 5 do wyboru | 230 kN·m | 1,2% |
| Kątowa | Bell 206 (ogon) | 14 kg | 1 / 1,5 / 2,35 do wyboru, skręca o 90° | 60 kN·m | 1,5% |
| Główna śmigłowca | Bell 206 | 72 kg | 2 / 3 / 4 / 6 do wyboru, maszt u góry, wał ogonowy na wprost | 130 kN·m | 2,5% |

Przełożenie 3,83 znaczy, że wyjście kręci się 3,83 raza wolniej i ma tyle razy większy moment. Do strat dochodzi mieszanie
oleju, największe, gdy jest zimny. Większość silników mieści się w tych momentach. Merlin daje do 85 kN·m, więc uciągnie go
sekwencyjna, planetarna albo śmigłowcowa, a R-4360 tylko planetarna, bez pełnej mocy startowej. CVT jest dla małych silników.

- **Ręczna**: pusta ręka wrzuca bieg wyżej, z kucaniem niżej. Synchronizatory potrzebują pół sekundy. Redstone to pedał sprzęgła:
  pełny sygnał rozłącza napęd, słabszy każe sprzęgłu się ślizgać i je ściera. Wsteczny w biegu zgrzyta i niszczy zęby.
- **Sekwencyjna** zmienia biegi w jedną dziesiątą sekundy, ale tylko po kolei. Impuls redstone z prawej strony to bieg wyżej,
  z lewej niżej. Każda zmiana pod obciążeniem trochę zużywa kły.
- **Automatyczna** ma pozycje P, R, N, D i L i sama szuka najwyższego biegu, który silnik uciągnie. Sygnał od 1 do 6 to
  najwyższy dozwolony bieg. Bez oleju nie ma ciśnienia i nie ruszy.
- **CVT** cały czas dobiera przełożenie tak, żeby silnik miał co robić. Sygnał od 1 do 15 ustawia je na stałe.
- **Reduktor, kątowa i śmigłowcowa** nie mają biegów. Przełożenie zmienia się kluczem płaskim, gdy wał stoi. Kątową obraca klucz Create.

**Dźwignia zmiany biegów** stoi na podłodze, ścianie albo suficie. Na płytce są biegi jej skrzyni; kliknij ten, który chcesz.
Impulsy redstone po bokach dźwigni też zmieniają biegi. Dźwignia, która dotyka skrzyni, działa od razu. Stojąca dalej, na
przykład w kokpicie, potrzebuje połączenia:

- **Cięgno** to stalowy pręt z przegubami: kliknij nim dźwignię, potem skrzynię (albo odwrotnie). Biegnie tylko prosto, do 6 m,
  i nic nie może stać na drodze, sama skrzynia też nie: pasuje do dźwigni z boku albo wyżej. Bieg wchodzi od razu. Blok
  postawiony później na drodze cięgna je blokuje.
- **Linka** prowadzi, którędy chcesz, do 32 m. Kliknij nią dźwignię, potem kolejne ściany, podłogi i sufity, na których mają
  być uchwyty, i na końcu skrzynię. Przez ścianę grubości jednego bloku przejdzie sama. Im dłuższa i bardziej kręta, tym
  później wchodzi bieg: kilka metrów to jedna dziesiąta sekundy, najdłuższa z wieloma zakrętami ponad sekundę.
- Podczas zakładania widać zielony przebieg (czerwony, gdy się nie da), a pod celownikiem długość albo powód. Kucnięcie
  i kliknięcie cofa ostatni uchwyt. Jeden przedmiot to jeden metr.
- **Klucz płaski** na dźwigni zdejmuje połączenie i oddaje materiał. Gogle pokazują długość i opóźnienie.
- Dźwignie ze starszych światów, które stały dalej od skrzyni, dostają linkę same.

- **Olej** wlewasz i spuszczasz kanistrem, gdy wał stoi. Bez niego zęby zacierają się, pod pełnym obciążeniem w kilka minut.
- **Za duży moment** łamie zęby, tym szybciej, im bardziej go za dużo. Zepsuta skrzynia nie przenosi napędu, dopóki nie
  naprawi jej zestaw naprawczy.
- **Sprzęgło i pas** się ścierają. Kliknij skrzynię nową tarczą sprzęgła, a CVT stalowym pasem.
- **Gogle** pokazują bieg, obroty, moment, poślizg, straty, temperaturę i zużycie. Komparator daje numer biegu (wsteczny to 15),
  a przy skrzyniach bez biegów temperaturę oleju.
- **Materiały**: koła niklowe trzymają większy moment, tytanowe są lżejsze, obudowa magnezowa jest lżejsza, stalowa mocniejsza,
  a tarcza ceramiczna mocniej chwyta.
- Create niszczy wały szybsze niż 256 obr./min, więc nadbieg kończy się na tej prędkości.

## Siły na maszynie

Silnik działa na pojazd tak jak prawdziwy:

- **Moment oporowy.** Śmigło kręci się w jedną stronę, więc maszyna w drugą. Samolot z jednym dużym śmigłem się przechyla,
  a śmigłowiec z jednym wirnikiem bez śmigła ogonowego wiruje. Pomagają dwa śmigła kręcące się w przeciwne strony, śmigło
  ogonowe albo lotki.
- **Żyroskop.** Szybko wirujące części nie dają się łatwo przechylić i spychają maszynę w bok. Najmocniej czuć to w silniku
  rotacyjnym, w którym kręci się cały silnik.

Jeśli wolisz latać bez tego, ustaw `torqueReaction` i `gyroscopicForces` na 0.

## Paliwa

Mieszalnik Create:

- 1 węgiel + 250 mB wody, podgrzane → 250 mB nafty lotniczej
- cukier + 250 mB nafty, podgrzane → 250 mB benzyny lotniczej
- lód → 100 mB ciekłego tlenu, zbity lód → 900 mB
- bryłka żelaza + 500 mB wody, mocno podgrzane (ciasto płomyka) → 500 mB ciekłego wodoru
- 2 żelazne blachy + miedziana blacha + 1000 mB ciekłego tlenu → butla z ksenonem

Ładunek paliwa stałego robi się na stole z prochu, węgla i cukru. Przepisy na części, stół montażowy, śruby i narzędzia są na
zwykły stół rzemieślniczy i pokazuje je JEI.

Materiały na części (blachy ze sztabek robi prasa):

- 2 mączki kostne + węgiel + 250 mB wody, podgrzane → magnez
- 4 kulki gliny + węgiel, podgrzane → aluminium
- 4 czerwone piaski + sztabka magnezu + węgiel, mocno podgrzane → 2 tytany
- 2 czernity + sztabka żelaza + kwarc, mocno podgrzane → 2 stopy niklu
- prasa z misą: 2 węgle + 3 nitki + kulka szlamu, podgrzane → 2 płyty węglowe
- prasa z misą: 2 kwarce + 2 węgle + kulka gliny, mocno podgrzane → 2 płyty ceramiczne

Wielkie rakiety opróżniają własne zbiorniki w kilka sekund: Merlin i RS-25 w około 6-8 s, F-1 w około 6 s. Postaw duże
zbiorniki tak, żeby dotykały silnika, bo żadna rura tyle nie poda.

## Ustawienia

`config/aeroengines-server.toml` (na serwerze: plik serwera) albo ekran ustawień moda:

| Klucz | Domyślnie | Znaczenie |
|---|---|---|
| `thrustScale` | 10 | mnożnik ciągu; 1 to prawdziwy ciąg |
| `fuelScale` | 10 | mnożnik zużycia; 1 to prawdziwe zużycie przy wiadrze 1000 l |
| `stressUnitsPerKilowatt` | 40 | SU na kilowat na wale |
| `energyPerKilowatt` | 5 | FE na tick za każdy kilowat; przy 5 jedno FE to 10 J |
| `ionThrustScale` | 100 | dodatkowy mnożnik ciągu silnika jonowego |
| `overheatingAndWear` | tak | zużycie i awarie |
| `starterBattery` | tak | rozruch zużywa ładunek |
| `dangerousExhaust` | tak | wydech, wloty i gorące rury działają na stworzenia |
| `exhaustFumes` | tak | spaliny trują w zamkniętych pomieszczeniach |
| `failureExplosion` | 0 | siła wybuchu przy awarii (TNT ma 4) |
| `handLimitKg` | 100 | najcięższy silnik na ręce; bardzo duża liczba wyłącza żurawie |
| `craneInCreative` | tak | żuraw potrzebny też w trybie kreatywnym |
| `carriedEnginesSlowDown` | tak | noszone silniki spowalniają |
| `enginesNeedBolts` | tak | nieprzykręcone silniki odpadają |
| `engineOil` | tak | silniki i skrzynie potrzebują oleju |
| `gearboxTorque` | 1 | mnożnik momentu, który wytrzymują skrzynie biegów |
| `carburettorIcing` | tak | gaźniki zamarzają |
| `compressorStalls` | tak | pompaż sprężarki |
| `foreignObjectDamage` | tak | to, co wpadnie do wlotu, niszczy silnik |
| `dustWear` | tak | kurz zużywa silniki |
| `engineFires` | tak | silniki mogą się zapalić |
| `engineFireSpreads` | nie | ogień przenosi się na palne bloki obok |
| `torqueReaction` | 1 | moment oporowy śmigła; 0 wyłącza |
| `gyroscopicForces` | 1 | siły żyroskopowe; 0 wyłącza |

Każdy gracz ma też swoje ustawienia w `config/aeroengines-client.toml`:

| Klucz | Domyślnie | Znaczenie |
|---|---|---|
| `enginesShake` | tak | pracujące silniki drżą na mocowaniach |
| `hotPipesGlow` | tak | rozgrzane rury świecą na czerwono |
| `trailsAndDust` | tak | smugi, kurz i woda zwiewana z ziemi |
| `realisticHearing` | tak | odległość, ściany i ruch zmieniają dźwięk |

Dlaczego ×10: w Sable zwykły blok waży tonę, więc samolot z bloków jest około dziesięć razy cięższy od prawdziwego tej
wielkości. Mnożnik zachowuje prawdziwy stosunek ciągu do masy.

## Dźwięki

Nie są nagraniami. Program liczy je z tego, co dzieje się w silniku:

- **Tłokowe**: w każdym cylindrze gaz jest zasysany, sprężany, spalany i wypuszczany, a fala z każdego wybuchu biegnie rurą
  do wylotu i odbija się z powrotem. Liczą się wymiary cylindrów, kolejność zapłonów, długość rur i liczba wylotów, dlatego
  bokser bulgocze, a V12 wyje. Do tego dochodzą ssanie, zawory, stukanie diesla i wycie sprężarki.
- **Turbiny i odrzutowe**: łopatki wirników, zęby przekładni, szum strumienia i trzaski fal uderzeniowych. Wentylator dużego
  silnika przy pełnej mocy brzęczy, bo końce łopatek są szybsze od dźwięku.
- **Elektryczny**: magnesy, łożyska i falownik.
- **Skrzynie biegów**: zęby, które się mijają. Skośne śpiewają, proste wyją, a pas CVT szumi. Wysokość zależy od obrotów, a głośność od momentu.

**Im wyższy sygnał redstone, tym wyższe obroty, głośniej i ostrzej.** Tłokowy ma sześć pętli, od biegu jałowego do mocy
startowej, i płynnie przechodzi między nimi, więc każdy stopień słychać. Gdy się rozpędza, pracuje ciężej, a gdy szybko ujmiesz
gazu, cichnie i strzela z wydechu (diesel nie strzela). Rozruch i gaśnięcie są osobne dla każdego silnika tłokowego. Śmigła
nie ma w tych dźwiękach, bo silnik może kręcić czymkolwiek.

**Dźwięk zależy też od tego, gdzie stoisz.** Silnik, który się zbliża, brzmi wyżej, a gdy odlatuje, niżej. Z daleka i zza ściany słychać
głównie basy, a odrzutowiec najgłośniej od tyłu. Gdy silnik przerywa, naprawdę wypadają pojedyncze zapłony. Pompaż, ptak
we wlocie i pożar mają własne dźwięki. Tłumienie ścian wyłącza się samo, gdy masz moda Sound Physics Remastered.

`tools/Ride.java` odtwarza silnik bez gry, sygnał po sygnale, i mierzy głośność oraz wysokość każdego stopnia.

## Skąd dane

[O-320](https://en.wikipedia.org/wiki/Lycoming_O-320),
[R-1820](https://en.wikipedia.org/wiki/Wright_Cyclone_series),
[V-1650](https://en.wikipedia.org/wiki/Packard_V-1650_Merlin),
[PT6A](https://engineering.purdue.edu/~propulsi/propulsion/jets/tprops/pt6a.html),
[T700](https://www.geaerospace.com/sites/default/files/datasheet-T700-701D.pdf),
[J85](https://en.wikipedia.org/wiki/General_Electric_J85),
[CFM56-3](https://www.caa.co.uk/Documents/Download/3939/984aa08e-5352-4da9-824b-309ec7cec37d/3017),
[Merlin 1D](https://en.wikipedia.org/wiki/SpaceX_Merlin),
[Rutherford](https://en.wikipedia.org/wiki/Rutherford_(rocket_engine)),
[Le Rhône 9C](https://en.wikipedia.org/wiki/Le_Rh%C3%B4ne_9C),
[Gipsy Major](https://en.wikipedia.org/wiki/De_Havilland_Gipsy_Major),
[Jumo 205](https://en.wikipedia.org/wiki/Junkers_Jumo_205),
AE50R ([Wikipedia](https://en.wikipedia.org/wiki/Austro_Engine_AE50R),
[producent](https://diamondaircraft.com/fileadmin/diamondaircraft/products/austro-engine/AE_R_Series_Factsheet.pdf)),
[R-4360](https://en.wikipedia.org/wiki/Pratt_%26_Whitney_R-4360_Wasp_Major),
[E-811](https://www.easa.europa.eu/en/downloads/114474/en),
[akumulator PB345V124E-L](https://en.wikipedia.org/wiki/Pipistrel_Velis_Electro),
[F119](https://en.wikipedia.org/wiki/Pratt_%26_Whitney_F119),
[GE90](https://en.wikipedia.org/wiki/General_Electric_GE90),
As 014 ([Wikipedia](https://en.wikipedia.org/wiki/Argus_As_014), [zużycie paliwa](https://www.pjet.aardvark.co.nz/argusv1.shtml)),
[Leduc 0.10](https://en.wikipedia.org/wiki/Leduc_0.10),
[15KS-1000](https://airandspace.si.edu/es/collection-objects/rocket-motor-solid-fuel-15-ks-1000-jato-jet-assisted-take-unit/nasm_A19680550000),
[RL10A-5](https://www.fplib.org/partners/mwade/engines/rl10a5.htm),
[RS-25](https://en.wikipedia.org/wiki/RS-25),
[F-1](https://en.wikipedia.org/wiki/Rocketdyne_F-1),
X3 ([Uniwersytet Michigan](https://news.engin.umich.edu/2017/10/thruster-for-mars-mission-breaks-records/),
[wyniki prób](https://pepl.engin.umich.edu/pdf/IEPC-2017-228.pdf))

Przybliżone, bez potwierdzenia w źródle: masa i przełożenie R-1820, moc ciągła i limity temperatur V-1650-7, masa i limit
temperatury PT6A-34, limit temperatury T700, limit temperatury i zużycie paliwa CFM56, zużycie paliwa silników tłokowych,
ciąg Rutherforda w próżni, bieg jałowy i zużycie paliwa Le Rhône, bieg jałowy E-811, masa (źródła podają różne) i zużycie
paliwa F119, masa As 014 (170 kg, inne źródło podaje 153), masa, średnica i zużycie paliwa silnika Leduc 0.10, obroty pompy
RL10A-5, temperatury X3. Masa 15KS-1000 to pusty egzemplarz z muzeum (27 kg), bez 35 kg paliwa policzonych z impulsu.
Pojemność akumulatora źródła podają różnie: od 10 do 12,4 kWh na sztukę. Obroty wału w grze są dobrane do Create
(najwyżej 256 obr./min).

Skrzynie biegów: przełożenia są katalogowe, ale piszę je z pamięci, bez potwierdzenia w źródle, tak samo jak masy i ilość
oleju. Sprawności i straty są typowe dla danego rodzaju, a moment przeliczony na wolne wały Create.

## Budowanie

Potrzebna Java 21. Do `libs/` trzeba włożyć `sable-neoforge-1.21.1-2.0.6.jar` oraz wyjęte z niego
`sable-companion-common-1.21.1-1.6.0.jar` i `veil-neoforge-1.21.1-4.3.2.jar`, a do `run/mods/` pliki Sable i Create
Aeronautics. Nie ma ich w projekcie, bo ich licencje nie pozwalają ich rozdawać.

```
gradlew build                 plik moda w build/libs, z testami jednostkowymi
gradlew runGameTestServer     testy w grze na serwerze, bez okna
gradlew runGameTestServer -Pheap=1300m     to samo z mniejszą pamięcią, gdy gra jest już otwarta
gradlew runShowcase           otwiera grę, sama ustawia i odpala silniki, zapisuje zrzuty w run/screenshots; bez dźwięku, chyba że z -Psound
gradlew runShowcase -Ptour=hands     tylko stół: robot składa silniki myszką
gradlew runShowcase -Ptour=crane     tylko żuraw, śruby i podstawka
gradlew runShowcase -Ptour=exhaust   tylko rury wydechowe i tłumiki
gradlew runShowcase -Ptour=realism   tablice przyrządów, pożar, dym, żar, kurz, oblodzenie, smuga i słyszalność
gradlew runShowcase -Ptour=looks     to samo, ale tylko to, co widać (krócej)
gradlew runShowcase -Ptour=glow      żar rur i dysz w dzień, o zmierzchu, w nocy i przy lampie
gradlew runShowcase -Ptour=steam     para nad gorącym silnikiem w deszczu
gradlew runShowcase -Ptour=gearbox   skrzynie biegów, dźwignia i ich montaż
gradlew runShowcase -Ptour=boxtable  tylko stół ze skrzyniami (krócej)
gradlew runShowcase -Ptour=linkage   cięgna i linki, i zakładanie linki kliknięciami
```

Robot (`RobotHand`) pracuje przy stole tak jak gracz, samymi ruchami myszki. W testach na serwerze składa każdy z 24 silników i każdą z 7 skrzyń
w oknach różnej wielkości i rozbiera go z powrotem, więc wiadomo, że wszędzie da się dosięgnąć. Nie ma go w pliku moda.

`tools/PanelPreview.java` rysuje tablicę przyrządów dowolnego silnika bez gry. Obłoki dymu, pary i kurzu rysuje `tools/Puffs.java`.

Modele, tekstury i dźwięki powstają z programów w `tools/`:

```
javac -d build/tools tools/*.java
java -cp build/tools ModelGen src/main/resources build/previews [id,id…]
java -cp build/tools SoundGen src/main/resources/assets/aeroengines/sounds <ścieżka do ffmpeg> build/wav
python tools/gen_data.py     przepisy, masy, tagi, lista dźwięków
```

Każdy silnik ma jeden plik modelu, zwrócony na północ. Obraca go i cieniuje `EngineModel`, więc w `blockstates` nie ma
obrotów. Kolektory między silnikiem a rurami liczy w grze `HeaderShape`.
Rury składa z prostych odcinków i kolanek `ExhaustModel`. W ekwipunku zamiast modelu jest obrazek z `textures/item/icon`, który też robi `ModelGen`.

Kolejność montażu jest w `tools/assembly.txt`: jedna linia to jeden etap (części modelu, przedmiot, ile miejsc,
czym i iloma śrubami trzymane, co wchodzi pod spód). `gen_data.py` robi z niej przepisy `engine_assembly`, a `ModelGen`
sprawdza, czy każda część modelu jest w dokładnie jednym etapie, i zapisuje w `engine_parts`, które ściany modelu do niej
należą i gdzie na modelu są otwory na śruby. Dlatego po zmianie modelu trzeba uruchomić oba.
Paczka danych może zmienić etapy bez zmiany moda.

## Licencja

LGPL-3.0-only (`COPYING.LESSER`, `COPYING`). Napisy na ekranie stołu są krojem JetBrains Mono na licencji SIL OFL 1.1
(`assets/aeroengines/font/jetbrains_mono_ofl.txt` w pliku moda).
