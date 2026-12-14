# VERA 1.0.0 — Uživatelská příručka

## Co je VERA

VERA rozhoduje o tom, co se bude digitalizovat příště, a
uchovává, proč se tak rozhodlo.

- **Čtenáři, zaměstnanci a projekty navrhují** dokumenty z knihovního katalogu.
- **Kurátoři rozhodují** o návrzích a starají se o schválenou práci ve své oblasti.
- **Plánovači** (digitalizační kurátoři) rozvrhují práci podle kategorií a sestavují z ní
  **digitalizační seznamy** pro skenovací pracoviště.
- VERA **sleduje každý dokument**, dokud není zveřejněn v Krameriovi, a upozorňuje na to, co mu
  stojí v cestě: problémy v katalogizačním záznamu, pravidlo, které digitalizaci zakazuje, nebo
  digitalizát, který už existuje v registru, například v Krameriovi nebo Registru digitalizace (RDCZ).

VERA katalogizační záznamy neupravuje. Když má záznam problém, VERA vás odkáže do katalogu, a
jakmile je záznam opraven tam, požádáte VERA, aby si ho přečetla znovu.

Příručka je určena těm, kdo s VERA pracují každý den. Instalaci a správu systému popisuje
[Příručka správce](admin-guide.md).

## Role

To, co ve VERA vidíte, závisí na vašich rolích. Přiděluje je správce, nebo je dostanete s
přihlášením (například všichni zaměstnanci knihovny dostanou roli Zaměstnanec). Rolí můžete mít
víc; pak máte všechno, co dává každá z nich. Své role najdete v **Předvolby → Účet**.

| Role | Pro koho | Co můžete dělat | Položky v bočním panelu |
|---|---|---|---|
| **Čtenář** (`reader`) | badatelé a čtenáři | navrhovat dokumenty a sledovat své žádosti; nejvýše 10 položek najednou a 100 přijatých položek denně | Moje dokumenty |
| **Zaměstnanec** (`staff`) | zaměstnanci knihovny | totéž co čtenář, s denním limitem 300 | Moje dokumenty |
| **Projektový pracovník** (`project-user`) | ti, kdo vedou financovaný projekt | zakládat projekty a vést ty, které spravujete; sledovat dokumenty a záměry svých projektů; limity jako zaměstnanec | Moje dokumenty, Projekty, Záměry |
| **Kurátor** (`curator`) | kurátoři fondu nebo linie práce | rozhodovat o návrzích ve své správě žádostí; validovat, přeřazovat, pozastavovat a zveřejňovat ve své správě kategorií; rozhodovat o projektech | Moje dokumenty, Digitalizace, Žádosti, Validace, Projekty, Kategorie, Moje úlohy |
| **Digitalizační kurátor** (`dig-curator`) | plánovači digitalizace | plánovat práci: digitalizační seznamy (každý nejvýše 500 položek), záměry, rozložení kategorií, všechny projekty; ve své správě vše, co kurátor | jako kurátor, navíc Digitalizační seznamy, Rozložení kategorií, Záměry |
| **Správce** (`admin`) | správci systému | všechno a všude; navíc rušení omezení, uživatelé, pluginy, hooky, systémové oznámení | všechny položky |

**Správa** znamená, za co odpovídáte:
- **správa žádostí** určuje, které *návrhy* vidíte a o kterých rozhodujete (například
  *Periodika*);
- **správa kategorií** určuje, o kterou *schválenou práci* se staráte (kategorie stromu a vše pod
  ní).

Role říká, co smíte dělat; správa říká, na čem. Správy žádostí nastavuje správce systému; správu
kategorií lze přidělit na stránce Kategorie.

---

## 1. Přihlášení a odhlášení

![Přihlašovací stránka](images/login-page.png)
*Snímek: stránka „Přihlášení do systému VERA“ se způsoby přihlášení a volbou Jazyk.*

1. Otevřete VERA v prohlížeči. Uvidíte **Přihlášení do systému VERA** s místním přihlášením. OIDC přihlášení se objeví, až ho správce nastaví; další způsoby
   přihlášení se ukážou podle zapnutých instancí pluginů.
2. Chcete-li druhý jazyk, zvolte ho v poli **Jazyk** ještě před přihlášením. VERA si volbu
   zapamatuje.
3. Vyberte způsob přihlášení a postupujte podle něj. U místního účtu vyplňte **Uživatelské
   jméno** a **Heslo** a stiskněte **Přihlásit se**.
4. Po přihlášení se otevře první stránka z vašeho bočního panelu (u většiny lidí **Moje
   dokumenty**). Pokud vás k přihlášení poslal odkaz, vrátíte se na tento odkaz.

Je-li vyhlášeno **systémové oznámení** (například plánovaná odstávka), vidíte ho jako pruh nad
přihlašovacím formulářem už před přihlášením (viz [Systémové oznámení](#systemove-oznameni)).

**Místní účet.** Čerstvá instalace má místní účty zapnuté, ale registraci vypnutou. Pokud správce
registraci povolí, přihlašovací formulář nabízí **Ještě nemáte účet?** a **Vytvořit účet**:
1. Vyplňte **Vaše jméno**, **E-mail**, **Uživatelské jméno** a **Heslo** a stiskněte **Vytvořit
   účet**.
2. Otevřete e-mail od VERA a do 24 hodin klikněte na odkaz v něm. Váš e-mail se ověří a budete
   přihlášeni.
3. Pokud e-mail nepřišel, použijte **Poslat odkaz znovu**.

**Zapomenuté heslo** (jen u místních účtů): ve formuláři stiskněte **Zapomněli jste heslo?**,
zadejte e-mail svého účtu a stiskněte **Poslat odkaz**. Odkaz platí 1 hodinu. Nastavením nového
hesla se odhlásíte ze všech ostatních zařízení.

**Zatím nemáte přístup.** Tato zpráva znamená, že správce vašemu účtu zatím nepřidělil roli.
Požádejte knihovnu o přidělení.

**Odhlášení:** otevřete nabídku uživatele dole v bočním panelu (vaše jméno) a zvolte **Odhlásit
se**.

## 2. Jak se ve VERA vyznat

![Rozvržení VERA](images/shell.png)
*Snímek: vlevo boční panel s položkami a odznakem, vpravo stránka s lištou filtrů, seznamem a
panelem záznamu, dole v bočním panelu nabídka uživatele.*

### Boční panel

Boční panel obsahuje stránky, které vám vaše role dovolují otevřít, vždy ve stejném pořadí a bez
skupin. Stránka, kterou použít nemůžete, se vůbec nezobrazí. Na notebooku lze panel sbalit do
úzkého pruhu s dvoupísmennými zkratkami; najetím myší se na chvíli rozbalí.

Jediné číslo v bočním panelu je **odznak**: kolik uložených pohledů dané stránky pro vás má něco
nového (viz [Uložené pohledy a oznámení](#14-ulozene-pohledy-a-oznameni)).

Když běží některá z vašich úloh (například export), ukazuje se dole v panelu **Běžící úlohy**;
kliknutím na běh zobrazíte jeho podrobnosti a výsledek.

### Systémové oznámení

Když správce vyhlásí oznámení pro všechny (například *Katalog se právě načítá, hledání ještě
nenajde vše* nebo plánovanou odstávku), objeví se jako pruh nad obsahem každé stránky a na
přihlašovací stránce. Barva a ikona říkají jeho závažnost: **Informace**, **Varování** nebo
**Odstávka**. Má-li oznámení konec, pruh ukazuje **Do …** a po té chvíli sám zmizí. Zavřít ho
nelze: zůstává, dokud neskončí nebo ho správce neodebere. Nové oznámení se objeví do několika
minut i bez obnovení stránky.

### Nabídka uživatele

Dole v bočním panelu, pod vaším jménem:
- **Uložené pohledy**, **Oznámení**, **Zobrazení** a **Účet** otevírají záložky Předvoleb;
- **Vzhled**: Podle systému, Světlý nebo Tmavý;
- **Odhlásit se**.

### Seznamy, panely záznamů a filtry

Většina stránek je seznam s **panelem záznamu**: klikněte na řádek a jeho podrobnosti se otevřou
vedle seznamu (na telefonu přes něj). Akce záznamu jsou nahoře v panelu; méně časté najdete pod
**Další**. Vidíte jen akce, které smíte provést.

Nad seznamem je **lišta filtrů**:
- pole **hledání** (na stránce Digitalizace hledá název, ID v katalogu, svazek, signaturu a ČNB);
- několik filtrů přímo na liště, například **Stav**;
- **Přidat filtr** pro ostatní; filtry dat a čísel berou rozmezí;
- u každé hodnoty filtru je vidět, kolik záznamů by našla;
- **Vymazat vše** filtry zruší;
- některé stránky umějí seznam **seskupit** (například **Seskupit podle dávky**); seskupení mění
  jen zobrazení;
- **Digitalizace** a **Žádosti** umějí seznam **seřadit** (**Seřadit seznam**): v Digitalizaci
  **Nejurgentnější**, **Nejnovější žádost**, **Nejstarší žádost**, **Název**, **Signatura**; v
  Žádostech **Od nejstarší** a **Od nejnovější**;
- stránky pro zaměstnance (Žádosti, Validace, Moje úlohy, digitalizační seznam) mají v liště
  **Exportovat…**, které vyexportuje, co filtr právě ukazuje; v Digitalizaci se exportují vybrané
  řádky (viz [Export](#export-a-predani-seznamu-skenovacimu-pracovisti)).

Adresa v prohlížeči vždy obsahuje filtr, seskupení i vybraný záznam, takže můžete poslat odkaz,
který otevře přesně to, co vidíte. Cesty `/documents/<id>`, `/requests/<id>`, `/lists/<id>` a
`/tasks/<id>` otevřou příslušnou stránku s daným dokumentem, žádostí, seznamem nebo úlohou vybranou.

## 3. Navrhování dokumentů

Všichni, kdo smějí navrhovat, to dělají stejně: na stránce **Moje dokumenty** (nebo
**Digitalizace**) tlačítkem **Navrhnout…**. Kdo smí o návrzích i rozhodovat, vidí místo toho
**Přidat…** (viz [Navrhování jako kurátor](#navrhovani-jako-kurator-pridat)).

![Dialog Navrhnout, krok Položky](images/propose-items.png)
*Snímek: dialog Navrhnout… v kroku Položky, se způsoby přidání jako záložkami a třemi ověřenými
položkami v seznamu pod nimi.*

### Krok 1: Položky

Vysvětlení dialogu se zobrazuje pod jeho názvem. Dialog obsahuje jeden seznam položek. Můžete ho plnit kterýmkoli z těchto způsobů a libovolně je
kombinovat:

| Způsob | Co uděláte |
|---|---|
| **Identifikátor** | zvolte **Typ identifikátoru** (ID v katalogu, ČNB, ISBN, ISSN, čárový kód, signatura), napište hodnotu, případně **Svazek nebo číslo** a **Proč**, a stiskněte **Přidat**. Pokud hodnota není známým identifikátorem, změňte **Typ identifikátoru** nebo zadejte nový identifikátor; dialog přepne vybraný typ na nově rozpoznaný typ. |
| **Hledání v katalogu** | napište alespoň 3 znaky názvu nebo ID záznamu a přidejte výsledek; nebo vložte odkaz či ID záznamu (**Odkaz na záznam**, když v katalogu hledat nelze). Zobrazí se nejvýše 50 výsledků, přesná shoda s ID záznamu vždy první; je-li jich víc, VERA napíše *Zobrazeno prvních 50 výsledků — upřesněte hledání* |
| **Vložit seznam** | vložte **Položky, jedna na řádek**: `identifikátor ; svazek nebo číslo ; důvod`. Řádky začínající `#` se přeskočí. Zvolte typ, nebo **Rozpoznat typ** |
| **Nahrát soubor** | soubor CSV nebo TXT se stejnými sloupci |
| **Skenovat čárové kódy** | stiskněte **Začít skenovat** a skenujte čtečkou jednu knihu za druhou; každý kód se přidá hned, jak přijde. |

Při hledání VERA ukáže **Hledám v katalogu…**; při chybě **Hledání se nepodařilo.** a tlačítko **Zkusit znovu**. Když záznam nenajde, zobrazí jméno vybraného katalogu a text **v tom žádný záznam nenašel. Vložte adresu stránky záznamu, nebo jeho ID.** a nabídne pole **Odkaz nebo ID záznamu**.

Jakmile položka přibude, VERA ji vyhledá v katalogu a ukáže, co se po odeslání stane:

| Co uvidíte | Význam |
|---|---|
| **Nový** | práce na dokumentu neprobíhá; vznikne nový návrh |
| **Ve VERA** | o dokument už požádal někdo jiný a práce na něm běží; vaše žádost se k ní **připojí** a vy ji sledujete |
| **Už je váš** | o dokument už žádáte; přeskočí se |
| **Který svazek?** | záznam má víc svazků nebo čísel; vyberte jeden (nebo položku odeberte) |
| **Které záznamy?** | identifikátoru odpovídá víc katalogových záznamů; vyberte jeden nebo několik |
| **Jaký typ?** | vložený řádek může být víc typů identifikátoru; vyberte jeden |
| **Není v katalogu** / **Neznámý identifikátor** | takto navrhnout nelze |
| **Již dostupné** | digitalizát už existuje, i s odkazem: možná ho můžete rovnou číst |

Kontroly registrů a omezení, které neodpoví včas, ukazují **Ověří se po odeslání**: VERA je
provede po odeslání návrhu.

Až je seznam hotový, stiskněte **Pokračovat**.

### Krok 2: Podrobnosti

![Dialog Navrhnout, krok Podrobnosti](images/propose-details.png)
*Snímek: krok Podrobnosti s poli Název dávky, Proč a Projekt.*

- **Název dávky** (nepovinné, když posíláte víc položek): pojmenování tohoto odeslání, aby
  kurátoři viděli, že položky patří k sobě.
- **Proč**: váš důvod. Je nepovinný; důvod uvedený u položky má přednost. Čtete ho jen vy a
  kurátor, který rozhoduje.
- **Projekt** (nepovinné): pokud jste členem projektu, můžete navrhovat do něj. V *navrženém*
  projektu se položky schválí spolu s projektem; ve *schváleném* se o každé rozhoduje samostatně.

Stiskněte **Odeslat**.

### Krok 3: Odesláno

VERA ukáže, co se stalo: kolik položek bylo navrženo (*navrženo — čeká na posouzení*), kolik se
připojilo k práci, která už ve VERA je, a které byly přeskočeny. Odeslání dostane číslo dávky
(**Odesláno jako B-…**). Tlačítkem **Stáhnout přeskočené** si můžete uložit seznam toho, co se
neodeslalo.

### Limity

| Role | Položek najednou | Přijatých položek denně |
|---|---|---|
| Čtenář | 10 | 100 |
| Zaměstnanec, Projektový pracovník | 10 | 300 |
| Kurátor, Digitalizační kurátor, Správce | bez limitu | bez limitu |

Dialog ukazuje, kolik vám dnes zbývá, a upozorní vás hláškou **Blíží se denní limit**. Po
vyčerpání limitu uvidíte **Denní limit návrhů vyčerpán**; navrhovat můžete znovu další den (podle
pražského času). Přidáte-li víc položek, než smíte poslat najednou, zbytek se nepřidá; odešlete
přidané a pak navrhněte zbytek.

### Navržení z odkazu

Odkaz z jiné služby knihovny může otevřít **Navrhnout…** s jednou položkou už vyplněnou. Položka
se ověří jako každá jiná a nic se neodešle, dokud tlačítko pro odeslání nestisknete sami. Pokud
nejste přihlášeni, nejdřív se přihlásíte a vrátíte se na stejný odkaz.

### Navrhování jako kurátor: Přidat…

Pokud smíte o návrzích rozhodovat, tlačítko se jmenuje **Přidat…** a krok Podrobnosti nabízí
**Schválit hned**:
- zvolte **Kategorii** (kategorii bez podkategorií) a **Prioritu**, stejně pro všechny, nebo
  **Nastavit pro každou položku zvlášť**;
- nové položky přeskočí posouzení: každá se schválí, jakmile odpoví její kontroly, a přejde do
  **Digitalizace**;
- položka s existujícím digitalizátem čeká v **Žádostech** jako ostatní, protože přeskenování
  vyžaduje zdůvodnění.

## 4. Sledování vašich žádostí (Moje dokumenty)

![Moje dokumenty](images/my-documents.png)
*Snímek: Moje dokumenty se sloupcem Stav (Čeká na posouzení, Zařazeno, Dostupné) a jedním
otevřeným záznamem v panelu.*

**Moje dokumenty** obsahují vše, o co jste požádali. S rolí Projektový pracovník tu vidíte i to,
o co požádali ostatní členové vašich projektů.

Každý řádek ukazuje jednoduchý **stav**, ze kterého poznáte, zda čekat:

| Stav | Co znamená |
|---|---|
| **Čeká na posouzení** | kurátor zatím nerozhodl |
| **Nepřijato** | návrh byl zamítnut; po otevření si přečtete proč |
| **Staženo** | žádost jste stáhli |
| **Přijímá se** | návrh byl schválen a VERA čte jeho záznam z katalogu |
| **Kontroluje se** | VERA záznam kontroluje, nebo je nejdřív třeba něco vyřešit |
| **Nedostupné** | pravidlo (například autorskoprávní) digitalizaci nedovoluje |
| **Pozastaveno** | práce je zatím zastavena, nebo dokument nebylo možné digitalizovat; po otevření si přečtete proč |
| **Čeká na zařazení** | vše je v pořádku; čeká na zařazení do digitalizačního seznamu |
| **Zařazeno** | je v digitalizačním seznamu |
| **Dostupné** | je digitalizován; jakmile je zadán odkaz, otevřete ho tlačítkem **Číst** |

Pokud o stejný dokument požádal někdo před vámi, vaše žádost sleduje jeho práci a ukazuje její
stav.

Po otevření řádku uvidíte:
- **Stav**, **Podáno** a **Číst** (odkaz, jakmile lze sken číst);
- **Proč jsem žádal(a)** — váš důvod;
- veřejné **Vlastnosti** dokumentu;
- **Co se stalo** — dosavadní kroky: přijato, nepřijato, nedostupné, pozastaveno, digitalizováno,
  dostupné ke čtení. Jména zaměstnanců ani interní poznámky se tu nikdy nezobrazují.

Seznam zúžíte filtrem **Stav** a hledáním (**Hledat v mých dokumentech…**). Nad seznamem je
připravený pohled **Dostupné ke čtení**: ukazuje každý váš dokument, jakmile ho můžete číst, a
umí vás na něj upozornit (viz [Uložené pohledy](#14-ulozene-pohledy-a-oznameni)). Další pohledy si
můžete uložit sami.

### Stažení žádosti

Dokud je vaše žádost ve stavu **Čeká na posouzení**, můžete ji stáhnout:
1. Otevřete ji a zvolte **Stáhnout…**.
2. Potvrďte. (**Ponechat** dialog zavře bez stažení.)

Žádost už nikdo nebude posuzovat. Žádosti ostatních o stejný dokument platí dál. Stažení je
konečné: když požádáte znovu později, vznikne nová žádost.

## 5. Cesta dokumentu

Takto prochází dokument VERA a kdo ho posouvá:

1. **Návrh.** Někdo dokument navrhne. VERA ověří katalogizační záznam, existující digitalizáty a
   pravidla omezení. Pravidla nastavená správcem zařadí návrh do jedné či více **správ žádostí**;
   kurátoři těchto správ ho uvidí v **Žádostech**.
2. **Rozhodnutí.** Kurátor návrh schválí do kategorie s prioritou, nebo ho zamítne. Jedno
   rozhodnutí platí pro všechny, kdo o dokument žádali. O návrhu v navrženém projektu se rozhoduje
   spolu s projektem.
3. **Přijímá se.** VERA přečte záznam z katalogu a spustí kontroly: validační pravidla nad
   záznamem, pravidla omezení, registry.
4. **Validace.** Pokud kontroly najdou vadu (například chybějící počet stran), položka čeká ve
   **Validaci**, dokud o ní kurátor nerozhodne nebo dokud se záznam neopraví.
5. **Připraveno.** Když nic nestojí v cestě, položka je v **zásobníku** připravených k zařazení.
6. **V seznamu.** Plánovač ji zařadí do digitalizačního seznamu. Do data zahájení seznamu je
   **Naplánováno**, potom **Probíhá**.
7. **Digitalizováno.** Když je seznam označen jako hotový, jeho položky jsou digitalizované.
8. **Zveřejněno.** Kurátor přidá odkaz, kde lze sken číst (například v Krameriovi). Žadatelé
   uvidí **Dostupné** a mohou dokument číst.

Stránky pro zaměstnance ukazují podrobnější stav. Platí-li jich víc, zobrazí se první z této
tabulky:

| Stav | Význam |
|---|---|
| **Čeká na rozhodnutí** | návrh, o kterém ještě nikdo nerozhodl |
| **Přijímá se** | schváleno; VERA čte záznam |
| **Zamítnuto**, **Staženo** | práce neprobíhá; poslední žádost byla zamítnuta nebo stažena |
| **Pozastaveno** | kurátor práci pozastavil |
| **Nebylo možné digitalizovat** | takto označeno v seznamu |
| **Digitalizováno**, **Zveřejněno** | naskenováno; zveřejněno, jakmile má odkaz |
| **Zakázáno** | pravidlo omezení digitalizaci nedovoluje |
| **Zamítnuto při validaci** | kurátor uznal vady záznamu za podstatné |
| **Potřebuje validaci** | záznam má vady, o kterých zatím nikdo nerozhodl |
| **Ve frontě**, **Nepodařilo se přijmout**, **Připraveno**, **Naplánováno**, **Probíhá** | průběh práce |

Vada nalezená až po naskenování průběh nevrací; ukáže se vedle stavu jako *potřebuje validaci*
nebo *zamítnuto při validaci*.

## 6. Digitalizace: schválená práce

*Pro kurátory, digitalizační kurátory a správce.*

![Stránka Digitalizace](images/documents.png)
*Snímek: Digitalizace s filtry Stav, Rozhodnutí a Průběh, seznamem a panelem záznamu s kartami
Existující digitalizáty, Vady a Historie.*

Stránka **Digitalizace** ukazuje schválenou práci: každý dokument s pokusem o digitalizaci, dokud
není zveřejněn nebo pozastaven. Nerozhodnuté a zamítnuté žádosti jsou v **Žádostech**.

**Filtry** na liště: **Stav**, **Rozhodnutí**, **Průběh**. Pod **Přidat filtr**: Validace,
Zakázáno, Pozastaveno, Kategorie, Projekt, Priorita, Existující digitalizát, Žadatel, Strany,
Podáno a vlastnosti dokumentu. Seznam lze **Seskupit podle dávky** nebo **Seskupit podle
projektu**.

Panel záznamu ukazuje v tomto pořadí: kdo o dokument žádá; **Existující digitalizáty**; u
aktuálního pokusu jeho **Vady**, příjem (**Přijímá se**), **Digitalizaci** (seznam, termíny a
odkazy) a dřívější pokusy; **Katalogový záznam** (název, typ, signatura a počet stran, u každého
odkud pochází, a **Otevřít v katalogu ↗**); **Vlastnosti**; **Historii**.

Dvě věci se tu záměrně nedělají:
- rozhodnutí o návrhu — použijte **Rozhodnout v Žádostech**;
- rozhodnutí o vadě — použijte **Vyřešit ve Validacích**.

### Výběr více dokumentů

Tlačítkem **Vybrat** můžete zaškrtávat řádky, nebo **Vybrat všech N** odpovídajících filtru.
Nabídka **Akce** pak podle vašich rolí nabízí:
- **Nový seznam z vybraných** a **Přidat do seznamu**, kde seznam vyhledáte podle čísla nebo
  názvu (digitalizační kurátoři, viz [Digitalizační seznamy](#13-digitalizacni-seznamy));
- **Zadat vlastnost** (jen u vlastností, které smíte zadávat ručně);
- **Exportovat…** (soubor, viz [Export](#export-a-predani-seznamu-skenovacimu-pracovisti)).

**Ukončit výběr** výběr zruší.

## 7. Rozhodování o návrzích (Žádosti)

*Pro kurátory (v jejich správě žádostí), digitalizační kurátory a správce.*

![Žádosti s kartou Rozhodnout](images/requests-decide.png)
*Snímek: Žádosti seskupené podle dávky, jeden otevřený návrh s kartou Rozhodnout: Kategorie s
návrhem, Priorita a tlačítka Schválit a Zamítnout.*

**Žádosti** obsahují návrhy ve vašem dosahu: nejdřív ty, které čekají na rozhodnutí, potom
zamítnuté a stažené. U každého řádku je vidět, ve kterých správách žádostí je. Schválená žádost
přejde do **Digitalizace**.

Užitečné filtry: **Rozhodnutí**, **Správa žádostí**, Druh dokumentu, Projekt, Existující
digitalizát, Žadatel, Dávka, Žadatelé, **Po schválení projektu**. Seskupit lze podle **dávky**
nebo **žadatele**.

### Schválení

1. Otevřete návrh. Panel ukazuje kartu **Rozhodnout**, kdo žádá, **Zařazeno do** (správy a proč),
   **Existující digitalizáty**, **Katalogový záznam**, **Vlastnosti** a **Historii**.
2. Zvolte **Kategorii**. Musí to být kategorie bez podkategorií. Má-li VERA návrh, ukáže ho jako
   **Navrženo**; tlačítkem **Použít** ho převezmete.
3. Zvolte **Prioritu**: Naléhavá, Vysoká, Běžná nebo Nízká.
4. Stiskněte **Schválit**.

Schválí se všichni, kdo o dokument žádali, a dokument přejde do **Digitalizace**. Schválit můžete
do kterékoli kategorie, i mimo vlastní správu kategorií; o dokument se pak postarají její
kurátoři.

**Dokud kontroly běží** (*Kontroly ještě běží*), návrh schválit nelze: počkejte, až kontroly
odpoví. Zamítnout ho lze kdykoli.

**Existující digitalizát.** Pokud dokument už některý registr má (například *Kramerius ho už
má*), schválení znamená skenovat znovu. Tlačítko se změní na **Schválit k přeskenování** a musíte
vyplnit **Proč skenovat znovu** (například *existující sken má 150 dpi v odstínech šedi*).

### Zamítnutí

1. Stiskněte **Zamítnout**.
2. Vyplňte **Co se dozvědí**: o dokumentu, nikdy o něčích pohnutkách. Přečte si to každý žadatel.
3. Případně doplňte **Interní poznámku**, kterou čtou jen zaměstnanci.
4. Potvrďte.

Rozhodnutí je konečné. Požádá-li někdo později znovu, vznikne nová žádost.

### Schválení celé dávky

1. Zvolte **Seskupit podle dávky**.
2. V záhlaví dávky stiskněte **Schválit N…**.
3. Zvolte jednu kategorii a prioritu **pro všech N**; odškrtněte položky, o kterých chcete
   rozhodnout zvlášť.
4. Stiskněte **Schválit**.

Přeskenování a položky, které se ještě kontrolují, se hromadně nikdy neschvalují; vynechají se,
spočítají a čekají na vás v Žádostech. Hromadné zamítnutí neexistuje: zamítnutí nese důvod, který
čte každý žadatel.

### Návrhy z projektů

- V **navrženém** projektu jsou návrhy označené *schválením projektu se schválí i ona*. O
  jednotlivém návrhu můžete rozhodnout i dřív, než se rozhodne o projektu.
- Když je projekt **schválen**, jeho čekající návrhy zůstanou v Žádostech s označením **po
  schválení projektu** a s předvyplněnou prioritou projektu. Zvolíte jen kategorii a schválíte.

### Návrh mimo vaši správu

Otevřete-li odkaz na návrh v jiné správě žádostí, VERA řekne, že není ve vašem dosahu, a
rozhodnutí nenabídne. Rozhodují o něm jeho kurátoři.

## 8. Validace: kontroly katalogizačních záznamů

*Pro kurátory (v jejich správě kategorií), digitalizační kurátory a správce.*

![Validace seskupené podle vady](images/validations.png)
*Snímek: Validace seskupené podle vady, jedna otevřená položka s kartou Vady (Nevyřešené,
Zamítnuté, Přijaté), Znovu zkontrolovat a Zadat počet stran….*

Po schválení spustí VERA nad každým katalogizačním záznamem **validační pravidla**: je uveden
počet stran, jsou vyplněna povinná pole a podobně. Pravidlo, které najde problém, zaznamená
**vadu** a položka čeká ve **Validaci** (*Potřebuje validaci*). Stránka ukazuje také položky,
které zakazuje pravidlo **omezení**.

VERA katalogizační záznamy neupravuje. Vada se opravuje **v katalogu**; VERA pak záznam přečte
znovu. Jediný údaj, který zadáváte přímo ve VERA, je počet stran, který jste sami spočítali.

Filtry: **Validace**, **Kategorie**, Zakázáno, Vada, Priorita, Projekt, Čeká od. Seskupit lze
podle **kategorie** nebo podle **vady**.

### Co můžete s vadou udělat

| Situace | Co udělat |
|---|---|
| Záznam je chybný a lze ho opravit | Opravte ho v katalogu (**Otevřít v katalogu ↗**) a stiskněte **Znovu zkontrolovat**. Vada, kterou kontrola už nenajde, žádné rozhodnutí nepotřebuje |
| Chybí počet stran | **Zadat počet stran…**, vyplňte **Spočítané strany** a stiskněte **Uložit a znovu zkontrolovat** |
| Vada nevadí skenování | **Přijmout**: zaškrtněte **Co přijmout**, případně doplňte **Poznámku** (*proč je to přijatelné*) |
| Vada je vážná a takto se skenovat nemá | **Zamítnout…**: zaškrtněte **Které jsou podstatné**, vyplňte **Co se dozvědí** (čtou to žadatelé) a případně **Interní poznámku** |
| Přijali jste omylem | **Odvolat** vrátí položku zpět do validace |

Když jsou přijaty všechny současné vady, položka je Připravena. Zamítnutí platí, dokud vada
nezmizí: opravte záznam v katalogu, stiskněte **Znovu zkontrolovat** a zamítnutí samo pomine.

Jednou přijatá vada zůstává přijatá, i když ji pozdější kontroly najdou znovu. Nové rozhodnutí
potřebuje jen nová vada.

### Zakázané položky

Omezení stanoví pravidlo, nikdy člověk (například autorskoprávní pravidlo). O zakázané položce
rozhodovat nemůžete. Pokud si myslíte, že pravidlo na položku nesedí:
- stiskněte **Požádat o zrušení omezení…** a napište těm, kdo smějí omezení zrušit (správcům);
- když opakovaná kontrola omezení už nenajde, zmizí samo.

Žadatelé vidí *Nedostupné*.

V nabídce **Další** u položky najdete také **Přeřadit — kategorie, priorita…** a **Pozastavit…**
(viz další kapitola).

## 9. Péče o položky ve vaší správě

*Pro kurátory (v jejich správě kategorií), digitalizační kurátory a správce. Tyto akce jsou na
stránce **Digitalizace** v panelu záznamu, většinou pod **Další**.*

### Přeřazení

**Přeřadit — kategorie, priorita…** změní kategorii a prioritu aktuálního pokusu o digitalizaci,
dokud není naskenován. Přeřadíte-li ho do kategorie mimo vaši správu, předá se: zmizí z vašich
front, převezme ho ten, kdo danou kategorii spravuje, a vrátit ho nemůžete.

### Pozastavení a obnovení

**Pozastavit…** zastaví položku tam, kde je:
1. Vyplňte **Důvod** (čte ho každý žadatel, například *Odloženo — zařadí se příští čtvrtletí*) a
   případně **Interní poznámku**.
2. Potvrďte tlačítkem **Pozastavit**.

Pokud je položka v seznamu, vypadne z něj. Žadatelé uvidí *Pozastaveno*. Už naskenovanou položku
pozastavit nelze.

**Obnovit…** pozastavení zruší. Položka se vrátí do zásobníku, ne do svého dřívějšího seznamu, a
bude Připravena, jakmile jí nic jiného nebrání.

### Zveřejnění: přidání odkazu

Když je položka Digitalizována, přidejte, kde ji lze číst:
1. **Přidat odkaz…** (pod **Další**).
2. Zadejte adresu skenu nebo jeho PID (například `uuid:…`).
3. Stiskněte **Uložit**.

První odkaz položku **zveřejní** a žadatelé uvidí *Dostupné*. Položka může mít víc odkazů; první
je **hlavní**. U každého odkazu můžete zvolit **Nahradit odkaz…**, **Nastavit jako hlavní** nebo
**Odebrat odkaz…** (poslední odkaz odebrat nelze; nahraďte ho).

### Opakovaná kontrola a změna záznamu

- **Znovu zkontrolovat** (ve **Validaci**) přečte katalogizační záznam znovu a spustí všechny
  kontroly. Použijte ho po opravě záznamu v katalogu. Hromadné **Znovu zkontrolovat…** na stránce
  **Digitalizace** otevře potvrzovací dialog. Potvrďte tlačítkem **Spustit kontrolu**; VERA spustí běh a otevře ho.
  V něm zvolte **Stáhnout položky**; záložka **Chyby · N** i soubor obsahují všechny položky a chyby běhu, nejen šest
  položek zobrazených v panelu.
- Pokud katalog záznam nahradil jiným, dokument ukazuje *V katalogu nahrazeno* nebo *V katalogu
  už není*. **Změnit záznam…** připojí dokument ke správnému záznamu podle ID v katalogu; jeho
  žádosti i historie zůstanou.

### Položky, které se nepodařilo přijmout

Pokud se čtení položky z katalogu nezdařilo (*Nepodařilo se přijmout*), seskupte Digitalizaci
**podle dávky** a u dávky stiskněte **Zopakovat neúspěšné**.

## 10. Kategorie a správa

*Pro kurátory, digitalizační kurátory a správce.*

![Strom kategorií](images/categories.png)
*Snímek: strom Kategorie s vybraným listem, jeho čísly, Dokumenty zde a správou, s akcemi
+ Podkategorie, Rozčlenit…, Upravit…, Přidělit správu….*

Kategorie jsou **linie práce** uspořádané do jednoho stromu. Dokumenty se vždy zařazují do
**listu**, tedy kategorie bez podkategorií. Kategorie určuje také **správu**: kdo spravuje
kategorii, stará se o vše pod ní.

Strom začíná položkou **Všechny kategorie**. Volba **Zobrazit** určuje, jaké číslo se u každé
kategorie ukazuje (dokumenty, strany, připraveno, podíl v rozložení…). Po výběru kategorie
uvidíte její čísla, podíly jejích podkategorií ve zvoleném rozložení, **Dokumenty zde** (u
listu) a správu. **Vyžaduje pozornost** ukazuje sady podílů, které nedávají dohromady 100, a
větve, které nikdo nespravuje.

Strom můžete měnit jen uvnitř své správy; nejvyšší úroveň mění jen správce.

| Akce | Co dělá |
|---|---|
| **+ Podkategorie** | nová kategorie pod vybranou. U listu, který už obsahuje dokumenty, se nenabízí: rozčleňte ho |
| **Rozčlenit…** | rozdělí list s dokumenty: vytvoří jeho první podkategorii a přesune do ní všechny dokumenty (každý přesun se zapíše); podkategorie převezme celý podíl listu |
| **Upravit…** | přejmenuje nebo přesune kategorii; přesouvá se se vším pod ní a na novém místě začíná bez podílu |
| **Smazat…** | jen prázdný list: bez podkategorií, bez dokumentů a bez záměru, který by se na něj zaměřoval |
| **Přidělit správu…** | vyberte lidi (**Přidat člověka…**) a skupiny (**Přidat skupinu…**), kteří se o kategorii starají, a stiskněte **Uložit správu** |

Nová nebo přesunutá kategorie nemá v žádném rozložení **podíl**, dokud jí ho plánovač nedá; do té
doby je její sada označena ve Vyžaduje pozornost.

## 11. Projekty

*Stránku Projekty otevřou projektoví pracovníci, kurátoři, digitalizační kurátoři a správci. Do
projektu může navrhovat každý jeho člen.*

![Stránka projektu](images/project-page.png)
*Snímek: stránka projektu s kartami Oproti cíli, O projektu, Členové, Návrhy, Seznamy a Co
financoval a s akcemi Schválit…, Zamítnout…, Upravit.*

**Projekt** jsou peníze a termín: například grant na digitalizaci regionálních periodik. Členové
do něj navrhují dokumenty a kurátor rozhoduje, zda bude projekt pokračovat.

Stránka **Projekty** ukazuje probíhající a nadcházející projekty jako karty, skončené a zamítnuté
v tabulkách. Filtry: Rozhodnutí, Období, Tempo, Termíny projektu, Uplynulý čas, Dodáno.

### Založení projektu

1. Na stránce **Projekty** stiskněte **Nový projekt**.
2. Vyplňte **Název**, **Popis** (k čemu je), **Začíná** a **Končí** (obojí povinné) a případně
   **Cílový počet stran**.
3. Stiskněte **Navrhnout projekt**.

Projekt je **navržený** a vy jste jeho **vedoucím** a jediným členem.

### Členové

Na stránce projektu v kartě **Členové** stiskněte **Upravit**:
- zvolte **Vedoucího** (upravuje projekt i jeho členy; vždy je členem);
- **Přidat člověka…** nebo **Přidat skupinu…** (každý ve skupině je členem, dokud v ní je);
- **Uložit členy**.

Členové mohou do projektu navrhovat, dokud je navržený nebo schválený. Když člena odeberete, co
navrhl, v projektu zůstane. Člen bez role Projektový pracovník může do projektu navrhovat a vidět
jeho dokumenty v Mých dokumentech, ale stránku projektu otevřít nemůže.

### Rozhodnutí o projektu

*Pro kurátory, digitalizační kurátory a správce.*

- **Schválit…** nejdřív ukáže, co schválí a co přeskočí, a pak se zeptá na **Prioritu** (nastaví
  se jednou provždy). Čekající návrhy projektu zůstanou v Žádostech s označením *po schválení
  projektu* a kurátor každý zařadí do kategorie. O návrzích s existujícím digitalizátem se
  rozhoduje jednotlivě jako o přeskenování.
- **Zamítnout…** vyžaduje **Důvod**, který čte každý člen. Čekající návrhy projektu se zamítnou
  s tímto důvodem. Zamítnutí je konečné; chcete-li to zkusit znovu, založte nový projekt.

### Po schválení

Vedoucí může dál **Upravit** termíny a cíl (grant lze prodloužit); rozhodnutí a priorita zůstávají.
**Smazat…** lze projekt jen tehdy, když do něj zatím nikdo nic nenavrhl.

Stránka projektu ukazuje jeho postup **Oproti cíli** (podle plánu, nebo ve skluzu), jeho
**Návrhy**, **Seznamy**, ve kterých jsou jeho položky, a **Co financoval**. **Napsat
vedoucímu…** otevře zprávu jeho vedoucímu.

## 12. Záměry a rozložení kategorií

*Plánují tu digitalizační kurátoři a správci; projektoví pracovníci vidí záměry svých projektů.*

![Tabule Záměry](images/intentions.png)
*Snímek: tabule Záměry se sloupci Cíle, Výstup a Opakování a karta s čísly Naplánováno, Dodáno a
hodnocením tempa.*

**Záměr** říká, co chce knihovna v určitém období digitalizovat: rozsah (která práce, které
kategorie) a případně cílový počet stran a **rozložení** (poměry mezi kategoriemi). K záměru se
nic nepřipojuje: započítá se do něj každá položka, která odpovídá jeho rozsahu.

Každý záměr ukazuje tři čísla ve stranách:

| Číslo | Co počítá |
|---|---|
| **Naplánováno** | položky v rozsahu na seznamu, který začíná v období záměru |
| **Dodáno** | naplánované položky digitalizované v tomto období |
| **Výstup** | všechny položky v rozsahu digitalizované v tomto období |

S cílem karta ukazuje během období **Podle plánu** nebo **Ve skluzu**, **Plně naplánováno**,
když seznamy už cíl pokrývají, a na konci **Cíl splněn** nebo *Skončil — chybí N s.* Záměr
**Celkem** počítá vše, bez cíle a bez konce; nelze ho archivovat ani smazat. Každý projekt má
vlastní záměr, který se ukáže, jakmile se o projektu rozhodne.

### Vytvoření záměru

1. Na stránce **Záměry** stiskněte **Nový záměr**.
2. Vyplňte název a popis, jakou práci počítá (**Veškerá práce — s projektem i bez**, **Bez
   projektu**, nebo jeden projekt), **Kategorie** (celý strom nebo jeden podstrom), případné
   podmínky na vlastnosti dokumentů, **Počítá od** (po vytvoření pevné), **Končí** (prázdné: bez
   konce), **Cílový počet stran** a **Rozložení** (hlavní, snímek, nebo **Bez rozložení — počítat
   jen výstup**).
3. Stiskněte **Vytvořit záměr**.

Chcete-li později počítat od jiného dne, vytvořte z něj nový záměr (**Počítat od jiného data —
vytvořit z tohoto nový záměr**). **Archivovat** uchová záměr přesně tak, jak byl, jen pro čtení.
**Smazat…** ho odstraní; seznamy podle něj vygenerované si jeho název ponechají.

Ve sloupci **Opakování** jsou opakování: správce může nastavit (**Nové opakování**), aby se každý
týden, měsíc nebo čtvrtletí automaticky vytvořil nový záměr.

### Generování ze záměru

U záměru ve skluzu otevře **Vygenerovat dohnání — N s.** generování seznamu s počtem stran, který
je k dohnání potřeba. Karta nabízí také **Vygenerovat seznam** a **Vygenerovat vyrovnávací
seznam…**. Viz [Vygenerování návrhu](#vygenerovani-navrhu).

### Rozložení kategorií

Stránka **Rozložení kategorií** obsahuje rozložení: procenta pro každou sadu sourozeneckých
kategorií. Každé uložení vytvoří novou revizi; revizi lze pojmenovat jako snímek. Jedno aktivní
rozložení je **Hlavní** a nabízí se všude, kde je rozložení potřeba. Sada dává dohromady nejvýše
100 %; zbytek je *nepřiděleno* a je označen; 0 % znamená záměrně vyloučeno. Strom Kategorie umí
přepínačem zobrazit kterékoli rozložení.

## 13. Digitalizační seznamy

*Pro digitalizační kurátory a správce.*

![Digitalizační seznamy s otevřeným seznamem](images/lists.png)
*Snímek: Digitalizační seznamy s označeným seznamem po termínu, jeden otevřený seznam s čísly,
Na tomto seznamu, Započítává se do a akcemi Upravit, Zahájit hned…, Označit jako hotový…,
Exportovat….*

**Digitalizační seznam** je to, co skenovací pracoviště v určitém období zpracuje. Každý seznam
má číslo (například **L-2026-014**), název, termíny a položky.

| Stav seznamu | Význam |
|---|---|
| **Naplánovaný** | datum zahájení je teprve před ním; jeho položky jsou *Naplánováno* |
| **Probíhá** | od data zahájení; jeho položky jsou *Probíhá*. Ten den nikdo nemusí nic dělat |
| **Hotový** | označen jako hotový; jeho položky jsou digitalizované a seznam je historie |

Seznamy jsou seřazené tak, že nahoře jsou otevřené (naplánované a probíhající), nejnovější
první, pod nimi hotové. Pohled **Aktuální** ukazuje jen naplánované a probíhající. Nové položky se počítají od chvíle,
kdy jste pohled naposledy otevřeli; otevření je označí jako přečtené. Filtry:
**Stav**, **Vyžaduje pozornost** (Po termínu, Blokované položky, Prázdný, Pozdě nalezený
digitalizát, Potřebuje validaci), Běhy. Stránka ukazuje také, kolik položek je **připraveno k
zařazení**.

### Zásobník

Do seznamu lze zařadit jen položky ze **zásobníku**: připravené, v žádném jiném seznamu a bez
čehokoli, co by jim bránilo. Položka, která je ještě ve validaci, se do zásobníku dostane, až ji
validace pustí. Položka nikdy není ve dvou seznamech najednou.

### Sestavení seznamu

1. Na stránce **Digitalizační seznamy** stiskněte **Nový seznam**.
2. Vyplňte **Název** (například *Periodika, říjen*), **Kdy začíná** (**Začíná hned** nebo datum),
   kdy **končí** a případně **Cílový počet stran**.
3. Vlevo **Připraveno k zařazení** ukazuje zásobník. Hledejte v něm, zužte ho podle kategorie nebo
   vlastností dokumentů (například formát A4), vyberte položky a stiskněte **Přidat**.
4. Vpravo **Na tomto seznamu** jsou členové; nechtěné odeberete tlačítkem **Odebrat**.
5. **Započítává se do** ukazuje, do kterých záměrů se seznam započítá; odvozuje se z jeho položek
   a data zahájení.
6. Stiskněte **Uložit**.

Pokud mezitím některou z vašich položek zařadil do seznamu někdo jiný, uložení se u ní odmítne:
v zásobníku už není.

**Z Digitalizace:** vyfiltrujte stránku Digitalizace, **Vyberte** řádky a v **Akcích** zvolte
**Nový seznam z vybraných** nebo **Přidat do seznamu**. VERA řekne, kolik jich může zařadit (*7
z 10*) a proč ne ostatní (*Není Připraveno*, *V jiném seznamu*, *Zastaveno kontrolou*, *Již v
tomto seznamu*). Editor se pak otevře se zásobníkem vyfiltrovaným jako Digitalizace.

Digitalizační kurátor může mít v jednom seznamu nejvýše 500 položek.

### Vygenerování návrhu

Čerstvá instalace dodává implementaci *PriorityThenMix*, ale nemá její instanci. Až správce vytvoří
a zapne instanci generátoru seznamů, editor nabídne **Vygenerovat…**:
1. Zvolte generátor (**Pomocí**), záměr, kterým se **Řídit** (výchozí je Celkem), požadované
   **Strany** a případně **Kategorie** nejvyšší úrovně, kterých se držet.
2. Stiskněte **Vygenerovat návrh**. Výběry se objeví označené jako vygenerované: nejdřív nejvyšší
   priorita, potom nejstarší žádost, tak aby se naplnil podíl každé kategorie v rozložení.
   Kategorie, které se nedostává, je ohlášena i s důvodem.
3. **Použít tento návrh**, pak ho ručně upravte a uložte. Dokud seznam neuložíte, nic se
   neukládá.

Bez generátoru se seznamy sestavují ručně.

### Průběh seznamu

V panelu seznamu:
- **Zahájit hned…** zahájí naplánovaný seznam ještě dnes.
- **Upravit** otevře editor (termíny, název, položky), dokud seznam není hotový.
- Položka označená *⚠ Blokováno od zařazení* byla po zařazení zastavena kontrolou (zakázáno,
  potřebuje validaci, zamítnuto při validaci). Zůstává v seznamu, dokud ji v editoru neodeberete;
  pak se vrátí do fronty, dokud se problém nevyřeší.
- Položka, kterou skenovací pracoviště naskenovat nemohlo: otevřete její nabídku **⋯** a zvolte
  **Nebylo možné digitalizovat…** se **Zprávou**, kterou čte každý žadatel (například *Vazba je
  příliš těsná na bezpečné otevření; předáno do konzervace*). Položka zůstane v seznamu, označená,
  a označení seznamu jako hotového ji nepřesune.
- **Pozastavit…** u položky ji ze seznamu odebere a pozastaví (viz
  [Pozastavení](#pozastaveni-a-obnoveni)).
- **Napsat autorovi seznamu…** (u položky v Digitalizaci) otevře zprávu tomu, kdo seznam
  sestavil.

### Označení seznamu jako hotového

Seznam po datu konce, který není označen jako hotový, je **po termínu**. Když skenovací
pracoviště skončí:
1. Nejdřív označte položky, které nebylo možné digitalizovat.
2. Stiskněte **Označit jako hotový…**. VERA ukáže, co se stane: kolik položek přejde do
   Digitalizováno, kolik zůstane pozastaveno a co je blokováno.
3. Potvrďte.

Všechny otevřené položky seznamu se ten den stanou **digitalizovanými**. Hotovo je konečné:
seznam zůstane jako historie a nelze ho smazat.

### Smazání seznamu

**Smazat…** odstraní seznam, který není hotový; důvod se nežádá. Jeho položky se vrátí do
zásobníku (nebo do fronty, pokud jim teď něco brání) a každá si v historii ponechá číslo seznamu.

### Export a předání seznamu skenovacímu pracovišti

U seznamu nabízí **Exportovat…** exportní profily, například **Pro skenování** (CSV: signatura, čárový kód, název,
svazek a strany, seřazené podle signatury) a **Přehled** (XLSX). Export běží jako
úloha: sledujte ho pod **Běžící úlohy** dole v bočním panelu nebo na stránce **Moje úlohy** (správce:
**Úlohy**). Když
doběhne, přijde vám oznámení (pohled **Moje dokončené úlohy**) a soubor stáhnete jedním kliknutím
z oznámení nebo z **Výsledných souborů** daného běhu. Stejně lze exportovat Žádosti, Validace a
Úlohy podle filtru a vybrané řádky v Digitalizaci, vždy v rámci limitu řádků vaší role. Čtenáři
exportovat nemohou.

Seznam může skenovacímu pracovišti dorazit i sám: správce může nastavit hook, který při zahájení
seznamu pošle jeho export (například CSV *Pro skenování*) e-mailem nebo jinou cestou (viz
příručka správce, *Hooky*).

## 14. Uložené pohledy a oznámení

**Uložený pohled** je uložený filtr na jedné stránce. Ukazuje všechny záznamy, které mu právě
odpovídají, a říká vám, co je v něm **nového** od chvíle, kdy jste ho naposledy otevřeli.

### Uložení pohledu

![Uložení pohledu](images/watchlist-save.png)
*Snímek: otevřená záložka Aktuální hledání s nabídkou Uložit tento filtr jako pohled, polem pro
název a tlačítkem Uložit pohled.*

1. Nastavte na stránce požadované filtry (například **Stav: Zařazeno** v Mých dokumentech).
2. Nad seznamem se objeví záložka **Aktuální hledání**. Otevřete ji.
3. V části **Uložit tento filtr jako pohled** napište **Název pohledu** a stiskněte **Uložit
   pohled**.

Pohled se objeví jako záložka nad seznamem vedle záložky **Vše**. Chcete-li ho později změnit,
otevřete jeho záložku: **Aktualizovat pohled** uloží nový filtr, **Uložit nový pohled** vytvoří
další.

Kromě vlastních (osobních) pohledů sdílí správce **systémové pohledy** se skupinami nebo rolemi.
I ty vidíte jako záložky. **Uložit osobní kopii** z nich vytvoří vaši vlastní kopii. Nová VERA
je má připravené pro každou roli:

| Stránka | Systémový pohled | Pro koho |
|---|---|---|
| Moje dokumenty | **Dostupné ke čtení** | každého |
| Žádosti | **Čeká na rozhodnutí**, **Více žadatelů** | kurátory, digitalizační kurátory |
| Validace | **Vyžaduje kontrolu** | kurátory, digitalizační kurátory |
| Digitalizace | **Urgentní, bez kopie**, **Nelze přidat** | digitalizační kurátory |
| Digitalizační seznamy | **Aktuální** | digitalizační kurátory |
| Projekty | **Aktivní** | projektové pracovníky, digitalizační kurátory |
| Moje úlohy (správce: Úlohy) | **Moje dokončené úlohy** | kurátory, digitalizační kurátory, správce |
| Úlohy | **Selhalo za 7 dní**, **Běžící**, **Dokončené ručně spuštěné** | správce |
| Kategorie | **Bez správce** | správce |

Pohled **Běžící** zachytí jen dlouhé běhy (například načítání katalogu): krátký export skončí
dřív, než by se v něm objevil. Na konec vlastní úlohy upozorní **Moje dokončené úlohy**.

### Co je nové

- Záznam je v pohledu **nový**, když mu začne odpovídat od chvíle, kdy jste pohled naposledy
  otevřeli. Jeho záložka ukazuje **+N**.
- Odznak v bočním panelu počítá pohledy dané stránky, v nichž je něco nového (ne záznamy).
- Otevřením pohledu označíte jeho položky jako viděné. Přijetí e-mailu je jako viděné neoznačí.

### Upozornění: Předvolby → Uložené pohledy

![Předvolby, Uložené pohledy](images/preferences-watchlists.png)
*Snímek: Předvolby → Uložené pohledy s tlačítkem Povolit oznámení v tomto prohlížeči a tabulkou
Vaše pohledy s přepínači Doručování.*

V **Předvolbách → Uložené pohledy** (také v nabídce uživatele) najdete **Vaše pohledy**: osobní i
systémové, které můžete používat. U každého volíte kanál po kanálu, zda chcete být upozorňováni:
- **Oznámení v prohlížeči**: zapnuto u všech pohledů, jakmile stisknete **Povolit oznámení v
  tomto prohlížeči** a povolíte je v prohlížeči. Dřív se nic neposílá.
- **Každý doručovací kanál**, který knihovna nastavila (například e-mail přes poštovní server
  knihovny nebo chat), uvedený svým názvem. Tyto kanály jsou **vypnuté**, dokud je nezapnete.
  Pokud vás kanál nemůže zastihnout (váš účet nemá e-mail), řekne to.

Upozornění přijde, když záznam do pohledu **přibude**, ne když se změní záznam, který v něm už je.
Co odpovídalo v okamžiku zapnutí kanálu, se neposílá. E-maily se sbírají: nejvýše jeden za 15
minut, seskupený podle pohledů, s předmětem a záznamy, bez toho, co jste mezitím otevřeli; píší
se ve vašem jazyce. Oznámení v prohlížeči uvede první tři záznamy a *+N dalších*; kliknutím se
otevřou Předvolby → Uložené pohledy. Oznámení o dokončené úloze nabízí rovnou stažení jejího
souboru.

**Nechodí oznámení v prohlížeči?** V **Předvolbách → Uložené pohledy** stiskněte **Poslat
zkušební oznámení**. Pokud VERA napíše, že je push služba přijala, ale nic se neukáže, povolte
oznámení v nastavení prohlížeče a operačního systému (například režim Nerušit). *Tento prohlížeč
oznámení VERA blokuje* znamená, že je zakázal prohlížeč pro tento web.

Zde také své osobní pohledy přejmenujete (**Přejmenovat**), přeřadíte (**Nahoru**, **Dolů**) a
smažete (**Smazat**). Smazání pohledu se záznamů, kterým odpovídal, nijak nedotkne.

Pokud správce změní filtr systémového pohledu, který odebíráte, doručování se pozastaví, dokud
změnu nepotvrdíte tlačítkem **Zkontrolovat změněný filtr a pokračovat**.

### Předvolby → Oznámení

- **Neposílat oznámení** zastaví všechna oznámení, z pohledů i automatické e-maily. Vaše
  jednotlivé volby zůstanou uložené pro chvíli, kdy tuto volbu zrušíte.
- **Vypnout kanál všude**: **Bez** *název kanálu* (například oznámení v prohlížeči nebo e-mail) u
  všech pohledů a **Bez e-mailů z hooků** u všech automatických e-mailů, i budoucích.
- **E-maily z hooků**: automatické e-maily, které správce nastaví (například když o
  vaší žádosti někdo rozhodne nebo když je zveřejněn dokument, o který jste žádali). Každý zapnete
  nebo vypnete zvlášť.

### Odkaz v každém e-mailu

Každé oznámení, které vám VERA pošle, končí odkazem na správu oznámení.
Platí 30 dní, funguje **bez přihlášení** a otevře stránku **E-mailová oznámení**, kde můžete:
- zapnout **Neposílat oznámení**;
- vypnout kanál všude nebo zvolit **Bez e-mailů z hooků**;
- vypnout jednotlivé automatické e-maily, nebo **Vypnout všechny současné e-maily z hooků**;
- z e-mailu o pohledu zvolit **Zastavit oznámení pro „…“** daného pohledu.

Pokud jste přihlášeni jako vy, odkaz místo toho otevře vaše Předvolby. Pokud jste přihlášeni jako
někdo jiný, stránka to řekne a nic nezmění.

## 15. Psaní ostatním

VERA nevede konverzace: akce **Napsat…** otevřou váš vlastní e-mail s vyplněnými
příjemci a odkazem na záznam. Zprávu napíšete a odešlete sami; VERA si z textu nic neukládá.
Příjemci se určí ze záznamu, adresu tedy nikdy nepíšete:

| U čeho | Akce | Komu |
|---|---|---|
| návrh nebo položka ve validaci | **Napsat žadatelům…** | žadatelům |
| zakázaná položka | **Požádat o zrušení omezení…** | těm, kdo smějí omezení zrušit |
| projekt | **Napsat vedoucímu…** | vedoucímu projektu |
| položka v seznamu | **Napsat autorovi seznamu…** | tomu, kdo seznam sestavil |

Dialog ukáže, koho zpráva zastihne; kdo přes daný kanál dostupný není, je vynechán a jmenován.
Tyto akce se zobrazují jen tehdy, když správce zapne plugin *Pošta*. Čerstvá instalace má tuto
instanci vypnutou.

## 16. Předvolby

**Předvolby** otevřete z nabídky uživatele. Vaše předvolby vás následují do každého prohlížeče, ve
kterém se přihlásíte.

| Záložka | Co tam je |
|---|---|
| **Uložené pohledy** | vaše pohledy, jak o nich chcete být upozorňováni, a **Poslat zkušební oznámení** ([kapitola 14](#14-ulozene-pohledy-a-oznameni)) |
| **Oznámení** | Neposílat oznámení, vypnutí kanálu všude, E-maily z hooků |
| **Zobrazení** | **Jazyk** (čeština nebo angličtina), **Vzhled** (Podle systému, Světlý, Tmavý), **Hustota seznamů** (Pohodlná, Kompaktní), **Formát data** (ISO, Místní), **Úvodní záložky** (na které záložce se každá stránka otevře, nebo na naposledy použité) a boční panel na tomto zařízení |
| **Účet** | jméno, e-mail, **Identity pro přihlášení**, **Vaše role**, **Co smíte dělat** a **Pohledy, které můžete otevřít** |

**Změna jazyka:** **Předvolby → Zobrazení → Jazyk**. Jazyk lze zvolit i na přihlašovací stránce;
volba tam provedená se stane vaší.

## 17. Když něco nefunguje

| Co vidíte | Co to znamená |
|---|---|
| **Zatím nemáte přístup** | váš účet zatím nemá roli; obraťte se na knihovnu |
| **Stránku … nemůžete otevřít** | vaše role tuto stránku nezahrnují; pokud ji potřebujete, obraťte se na správce |
| *Tento dokument není ve vašem dosahu* / *Tato žádost už není ve vašem dosahu* | záznam je mimo vaši správu nebo projekty, nebo se o něm mezitím rozhodlo |
| *Mezitím o ní rozhodl někdo jiný.* | jiný kurátor byl rychlejší; seznam se obnoví |
| **Denní limit návrhů vyčerpán** | zkuste to zítra |
| *Zadejte alespoň 3 znaky.* (hledání v katalogu) | katalog se prohledává od tří znaků; napište víc |
| *Zobrazeno prvních 50 výsledků — upřesněte hledání.* | výsledků je víc; přidejte slovo z názvu nebo hledejte podle ID záznamu |
| pruh nahoře na stránce | systémové oznámení od správce; zmizí, až skončí |
| **VERA teď není dostupná** | server neodpověděl; nic uloženého se neztratilo; zkuste to za chvíli |
| **Něco se pokazilo** | **Načíst znovu**, nebo **Zkopírovat podrobnosti** pro toho, kdo se o VERA stará |

Každé odmítnutí vám ve vašem jazyce řekne proč. Chybí-li akce, kterou čekáte, pravděpodobně pro ni
nemáte roli nebo správu: nedostupné akce se skrývají, nezašedí se.

