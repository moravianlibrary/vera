# VERA 1.0.0 — Příručka správce

VERA rozhoduje, co Moravská zemská knihovna digitalizuje příště, a uchovává, proč. Čtenáři,
zaměstnanci a projekty navrhují dokumenty z katalogu, kurátoři o návrzích rozhodují, plánovači ze
schválené práce sestavují digitalizační seznamy pro skenování a VERA sleduje každý dokument, dokud
není zveřejněn v Krameriovi.

Tato příručka je určena tomu, kdo VERA provozuje a nastavuje **přímo v aplikaci**: držiteli role
*Správce* (`admin`). Postupuje podle úkolů: kdo smí co dělat, jak se lidé přihlašují, které pluginy
propojují VERA s katalogem, registry a poštovním serverem, jak se posílají oznámení a co běží na
pozadí.

Instalací VERA na servery (Helm, Docker Compose, přímo na server), zálohováním, aktualizacemi a
tajnými údaji nasazení se příručka nezabývá. Najdete je v
[INSTALLATION.md](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md) a v
samostatné instalační příručce.

Texty *kurzivou* jsou popisky, které VERA zobrazuje v češtině. Pokud VERA používáte v angličtině,
použijte anglickou verzi příručky.

---

## 1. Než začnete

### 1.1 První přihlášení

První správce vznikne při instalaci VERA do prázdné databáze, z e-mailu a hesla zadaných při
instalaci (viz [INSTALLATION.md, kapitola 7](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#7-the-first-login)). Je to místní účet s rolí *Správce*.

1. Otevřete adresu VERA. Zobrazí se stránka *Přihlášení do systému VERA*.
2. V části *Přihlásit se účtem VERA* zadejte do pole *Uživatelské jméno* e-mail prvního správce,
   vyplňte *Heslo* a zvolte *Přihlásit se*.
3. VERA otevře první stránku z vašeho bočního panelu.

![Přihlašovací stránka s volbou jazyka a formulářem místního účtu](images/login-page.png)
*Přihlašovací stránka: jedna položka za každý zapnutý způsob přihlášení a volba Jazyk.*

Pokud uvidíte *Zatím nemáte přístup*, účet nemá žádnou roli; pokud přihlášení skončí hláškou
*Tento účet je pozastavený*, někdo ho pozastavil (viz [Řešení potíží](#10-reseni-potizi)).

Vždy musí existovat někdo, kdo smí spravovat přístup: VERA odmítne každou změnu, po které by
oprávnění `access.manage` nedržel nikdo (úpravou či smazáním role nebo změnou něčích rolí). Dejte
roli *Správce* brzy i druhému člověku, aby knihovna nezávisela na jediném účtu.

### 1.2 Co obsahuje nová VERA

| Kde | Co tam je |
|---|---|
| *Pluginy* | všechny dodávané implementace pluginů a tyto instance: *Místní účty* (zapnuto, registrace vypnutá), *Poštovní server* (vypnuto), *Pošta* (vypnuto) a dva exportní profily, *Pro skenování* (CSV) a *Přehled* (XLSX), oba zapnuté |
| *Správa uživatelů* | vy, šest dodaných rolí a správa žádostí *Výchozí* (záložní) |
| *Úlohy* | doba uchování běhů 90 dní, neúspěšných a zrušených 365 dní |
| *Systémové pohledy* | 13 pohledů pro jednotlivé role, například *Čeká na rozhodnutí* (Žádosti), *Aktuální* (Digitalizační seznamy), *Moje dokončené úlohy* a *Selhalo za 7 dní* (Úlohy); úplný seznam je v uživatelské příručce, kapitola 14 |
| *Záměry* | záměr *Celkový výstup*: počítá veškerou práci, bez cíle a bez konce |
| *Vlastnosti* | předdefinované *Počet stran*, *Typ dokumentu*, *Signatura* a *Název* |
| jinde | žádné kategorie, projekty, dokumenty ani plány spouštění |

Instalační data MZK navíc přidávají katalogové instance s pozastavenými plány zrcadlení;
obecná instalační data katalogy nepřidávají.

### 1.3 Vaše stránky

Boční panel je jeden plochý seznam. S rolí *Správce* vidíte všechny položky. Stránky, se kterými
pracuje tato příručka, jsou tučně.

| Položka | K čemu slouží |
|---|---|
| *Moje dokumenty* | co jste sami navrhli |
| *Digitalizace* | schválená práce v podrobnostech pro zaměstnance; také nepřijaté přírůstky seskupené podle dávky |
| *Žádosti* | návrhy čekající na rozhodnutí a zamítnuté návrhy |
| *Validace* | dokumenty zadržené vadami nebo omezeními |
| *Digitalizační seznamy*, *Projekty*, *Záměry*, *Rozložení kategorií* | plánování |
| **Kategorie** | strom kategorií a správa kategorií |
| **Úlohy** | všechny běhy na pozadí |
| **Plány spouštění** | co běží samo |
| **Správa uživatelů** | uživatelé, role, skupiny, správa žádostí, cesty dovnitř |
| **Pluginy** | implementace a instance pluginů |
| **Vlastnosti** | vlastnosti dokumentů a pokusů o digitalizaci |
| **Hooky** | zprávy odesílané, když se něco stane |
| **Systémové pohledy** | sdílené uložené filtry a kdo je vidí |
| **Systémové oznámení** | pruh s oznámením pro všechny nad každou stránkou a na přihlašovací stránce |

Nabídka uživatele v patě bočního panelu obsahuje vaše jméno, *Předvolby* (*Uložené pohledy*,
*Oznámení*, *Zobrazení*, *Účet*), volbu vzhledu a *Odhlásit se*. Když běží nějaká vaše úloha, pata
panelu ji ukazuje (*Běžící úlohy*); kliknutím ji otevřete.

Kdo otevře stránku, kterou jeho role nezahrnují, uvidí *Stránku … nemůžete otevřít*. Akce, které
člověk nesmí použít, se vůbec nezobrazují (nejsou jen zašedlé). Když zjišťujete, co kdo vidí,
dívejte se na jeho role, ne na vlastní obrazovku.

### 1.4 Jazyk

VERA mluví česky a anglicky.
- Na přihlašovací stránce přepnete jazyk volbou *Jazyk* ještě před přihlášením. Volba nahradí
  jazyk, který měl člověk nastavený.
- Po přihlášení si jazyk každý změní v *Předvolby → Zobrazení → Jazyk*. Jazyk patří člověku a
  platí v kterémkoli prohlížeči.
- Názvy, které lidé dávají záznamům, se ukládají v obou jazycích: role, správy žádostí, instance
  pluginů, kategorie, vlastnosti, plány spouštění, pohledy. Editor ukazuje název v jazyce, který
  právě používáte; *Přidat anglický název* / *Přidat anglický popis* doplní druhý. Záznam se
  zobrazí v jazyce čtenáře, jinak anglicky.

Vyplňte oba jazyky u všeho, co uvidí ostatní, například u popisu role nebo textu přihlašovacího
tlačítka.

### 1.5 Nastavení VERA krok za krokem

Každý krok potřebuje ten předchozí. Podrobnosti jsou v dalších kapitolách.

| Krok | Kde | Oddíl |
|---|---|---|
| 1. Poštovní server | *Pluginy* → *Poštovní server* | [4.7](#smtpmailer-dorucovaci-kanal) |
| 2. Přihlašování: místní účty, OpenID Connect knihovny | *Pluginy* | [3](#3-prihlasovani) |
| 3. Katalogové adaptéry a plány zrcadlení | *Pluginy*, *Plány spouštění* | [5.1](#51-katalog) |
| 4. Registry (Kramerius) a validace (MARC comparator) | *Pluginy*, *Plány spouštění* | [6](#6-validace-a-jejich-pravidla) |
| 5. Strom kategorií a správa kategorií | *Kategorie* | [5.2](#52-kategorie) |
| 6. Skupiny, správy žádostí, pravidla správy, členové záložní správy | *Správa uživatelů*, *Pluginy* | [2.4](#24-skupiny), [2.5](#25-sprava-zadosti) |
| 7. Klasifikátor a vlastnosti | *Pluginy*, *Vlastnosti* | [5.3](#53-vlastnosti) |
| 8. Generátor seznamů | *Pluginy* | [4.7](#prioritythenmix-generator-seznamu) |
| 9. Zprávy, hooky, vstupní odkazy | *Pluginy*, *Hooky* | [7](#7-hooky-a-oznameni) |
| 10. Lidé a jejich role | *Správa uživatelů* | [2.3](#23-uzivatele) |

---

## 2. Přístup: uživatelé, role, skupiny a správa

VERA odděluje dvě otázky:
- **co člověk smí dělat**, určují jeho **role**. Role je sada oprávnění; každé oprávnění má
  **rozsah**;
- **na čem to smí dělat**, určuje **správa** a **členství v projektech**: správa žádostí (o kterých
  návrzích rozhoduje), správa kategorií (která schválená práce je jeho) a projekty, jichž je členem.

**Skupina** nese odpovědnost (správu, členství v projektech), nikdy roli. Schopnosti člověk získá
jen rolí, kterou dostane přímo on.

### 2.1 Stránka Správa uživatelů

*Správa uživatelů* má pět pohledů:

| Pohled | Co ukazuje |
|---|---|
| *Uživatelé* | lidé a agenti (pluginy, které navrhují jako člověk), jejich role, skupiny a přístup |
| *Role* | role, jejich oprávnění a držitelé |
| *Skupiny* | skupiny, jejich členové a co členství dává |
| *Správa* | sady správy žádostí a správa kategorií |
| *Cesty dovnitř* | zapnuté způsoby přihlášení, kolik lidí se přes ně přihlašuje, a jejich výchozí role |

Po výběru záznamu vidíte podrobnosti: co člověk smí dělat a **jak k tomu přišel** (*ručně*,
*namapováno z …*, *přes* skupinu). *Prozkoumat vztahy* ukáže vazby záznamu na ostatní.

![Správa uživatelů, záznam uživatele s rolemi a jejich původem](images/access-user-record.png)
*Záznam uživatele: role s původem, skupiny, správa žádostí, správa kategorií, projekty.*

Zobrazení stránky vyžaduje `access.read`, jakákoli změna `access.manage`.

### 2.2 Role

#### Dodávané role

VERA instaluje šest rolí. Jsou to běžné role: můžete je upravit i smazat jako kterékoli jiné.
Identifikátorem role je její název malými písmeny se spojovníky (`dig-curator`); zobrazované názvy
a popis se ukládají v každém jazyce.

| Role | Český název | Pro koho | Položek na podání | Návrhů za den | Položek v digitalizačním seznamu | Řádků v exportu |
|---|---|---|---|---|---|---|
| `reader` | Čtenář | čtenáři a badatelé: podávají návrhy a sledují své žádosti; jen *Moje dokumenty* | 10 | 100 | — | 1 000 |
| `staff` | Zaměstnanec | zaměstnanci knihovny: oprávnění čtenáře s vyšším denním limitem | 10 | 300 | — | 1 000 |
| `project-user` | Projektový pracovník | zakládá projekty a vede ty, které spravuje; sleduje dokumenty a záměry svých projektů | 10 | 300 | — | 1 000 |
| `curator` | Kurátor | rozhoduje o návrzích ve své správě žádostí; ve své správě kategorií validuje, třídí, pozastavuje, zveřejňuje a opakuje nepřijaté přírůstky; rozhoduje o projektech | neomezeně | neomezeně | — | 1 000 |
| `dig-curator` | Digitalizační kurátor | plánuje práci: seznamy, záměry, rozložení a všechny projekty; ve své správě má i úkony kurátora; pozastavuje a obnovuje kdekoli | neomezeně | neomezeně | 500 | 5 000 |
| `admin` | Správce | všechna oprávnění v každém rozsahu | neomezeně | neomezeně | neomezeně | neomezeně |

„—“ znamená, že role nedává oprávnění, na které se limit vztahuje, takže se limit nepočítá.

#### Rozsahy

Rozsah oprávnění říká, na které záznamy oprávnění sahá. Editor rolí nabízí u každého oprávnění jen
rozsahy, které přijímá.

| Rozsah (na obrazovce) | Sahá na |
|---|---|
| *vlastní* | vlastní záznamy držitele (co sám navrhl, běhy, které spustil); rozsah se nevolí |
| *ve správě* | záznamy ve správě držitele: návrh v některé z jeho správ žádostí, nebo dokument či kategorii v jeho správě kategorií (i pod ní) |
| *v projektech* | záznamy projektů, které držitel vede, jichž je členem nebo do nichž patří přes skupinu |
| *vedené projekty* | projekty, které držitel vede |
| *vše* | všechny záznamy |

Oprávnění člověka jsou sjednocením jeho rolí: každé oprávnění v nejširším rozsahu, jaký mu
kterákoli role dává. Zákaz („deny“) neexistuje.

#### Co dávají dodávané role

Oprávnění jsou seskupena jako v editoru rolí. Kódy uvádíme, protože je používá editor rolí i
hlášky o odmítnutí.

| Oprávnění | Co umožňuje | Čtenář | Zaměstnanec | Projektový pracovník | Kurátor | Digitalizační kurátor | Správce |
|---|---|---|---|---|---|---|---|
| **Žádosti** | | | | | | | |
| `request.create` | podat návrh | vlastní | vlastní | vlastní | vlastní | vlastní | vlastní |
| `request.read_mine` | Moje dokumenty | vlastní | vlastní | v projektech | vlastní | vlastní | vlastní |
| `request.withdraw_own` | stáhnout vlastní žádost | vlastní | vlastní | vlastní | vlastní | vlastní | vlastní |
| `request.read` | žádosti ostatních | | | | ve správě | vše | vše |
| `request.decide` | schválit nebo zamítnout návrh | | | | ve správě | ve správě | vše |
| `request.read_ingest` | podrobnosti příjmu: dávka, text chyby | | | | ve správě | ve správě | vše |
| `request.retry` | spustit příjem znovu | | | | ve správě | ve správě | vše |
| `request.read_payload` | surové odpovědi | | | | | | vše |
| `project.read` | vidět projekty | | | v projektech | vše | vše | vše |
| `project.create` | založit projekt | | | vše | vše | vše | vše |
| `project.edit` | upravit projekt | | | vedené projekty | vedené projekty | vše | vše |
| `project.manage_members` | kdo je v projektu a kdo ho vede | | | vedené projekty | vedené projekty | vše | vše |
| `project.delete` | smazat projekt bez návrhů | | | vedené projekty | vedené projekty | vše | vše |
| `project.decide` | schválit nebo zamítnout projekt | | | | vše | vše | vše |
| **Pokusy o digitalizaci** | | | | | | | |
| `iteration.read` | dokumenty ostatních | | | | vše | vše | vše |
| `iteration.recheck` | znovu načíst záznam a spustit kontroly | | | | ve správě | ve správě | vše |
| `iteration.classify` | kategorie a priorita po schválení | | | | ve správě | ve správě | vše |
| `validation.approve` | přijmout nevyřešené vady | | | | ve správě | ve správě | vše |
| `validation.deny` | odmítnout, s důvodem | | | | ve správě | ve správě | vše |
| `validation.revoke` | vzít schválení zpět | | | | ve správě | ve správě | vše |
| `restriction.overrule` | zrušit omezení | | | | | | vše |
| `iteration.cancel` | pozastavit práci, s důvodem | | | | ve správě | vše | vše |
| `iteration.resume` | obnovit pozastavenou práci | | | | ve správě | vše | vše |
| `iteration.publish` | zadat odkaz, kde je digitalizát dostupný | | | | ve správě | ve správě | vše |
| **Plánování** | | | | | | | |
| `list.read` | vidět digitalizační seznamy | | | | | vše | vše |
| `list.create` | sestavit seznam, i generátorem | | | | | vše | vše |
| `list.edit` | členy a termíny | | | | | vše | vše |
| `list.delete` | vrátit členy seznamu do zásobníku | | | | | vše | vše |
| `intention.read` | vidět záměry | | | v projektech | | vše | vše |
| `intention.edit` | vytvářet a upravovat záměry | | | | | vše | vše |
| `intention.repeat` | opakované záměry | | | | | | vše |
| `mix.read` | vidět rozložení | | | | | vše | vše |
| `mix.edit` | vytvářet rozložení a upravovat podíly | | | | | vše | vše |
| `mix.manage` | archivovat rozložení, volit hlavní rozložení | | | | | | vše |
| **Kategorie** | | | | | | | |
| `category.read` | vidět strom | | | | vše | vše | vše |
| `category.edit` | přejmenovat, přesunout, rozčlenit | | | | ve správě | ve správě | vše |
| `category.grant_custody` | přizvat někoho ke správě větve | | | | ve správě | ve správě | vše |
| **Uložené pohledy** | | | | | | | |
| `watch` | ukládat pohledy | vlastní | vlastní | vlastní | vlastní | vlastní | vlastní |
| `watchlist.manage_system` | systémové pohledy a kdo je vidí | | | | | | vše |
| **Vlastnosti** | | | | | | | |
| `property.<klíč>.edit` | zadat vlastnost ručně, jedno za každou vlastnost | | | | | | |
| **Správa** | | | | | | | |
| `task.read_own` | úlohy, které jsem spustil(a), a jejich zrušení | | | | vlastní | vlastní | vlastní |
| `task.read` | úlohy všech a plány spouštění | | | | | | vše |
| `task.cancel` | zrušit běh někoho jiného | | | | | | vše |
| `task.schedule` | upravovat plány spouštění a dobu uchování | | | | | | vše |
| `plugin.read` | vidět pluginy | | | | | | vše |
| `plugin.configure` | nastavovat instance | | | | | | vše |
| `plugin.upload_code` | instalovat kód pluginů | | | | | | vše |
| `plugin.run` | spustit plugin hned | | | | | | vše |
| `hook.read` | vidět hooky | | | | | | vše |
| `hook.configure` | upravovat hooky | | | | | | vše |
| `announcement.manage` | nastavit nebo odebrat systémové oznámení | | | | | | vše |
| `property.define` | definovat vlastnosti | | | | | | vše |
| `access.read` | vidět uživatele, skupiny a role | | | | | | vše |
| `access.manage` | měnit je, včetně rolí | | | | | | vše |

Oprávnění `property.<klíč>.edit` vzniká s každou vlastností, kterou definujete (viz
[5.3](#53-vlastnosti)); žádná dodávaná role ho nemá, dokud ho nepřidělíte.

Některá oprávnění potřebují ve stejné roli jiné (například `request.decide` potřebuje
`request.read`, `plugin.configure` potřebuje `plugin.read`). Editor rolí potřebné oprávnění
zaškrtne sám a roli, které nějaké chybí, odmítne uložit.

#### Limity

| Limit (editor rolí) | Význam |
|---|---|
| *Položek na podání* | nejvyšší počet položek v jednom podání návrhů |
| *Návrhů za den* | přijaté položky na osobu za kalendářní den knihovny (Europe/Prague) |
| *Položek v digitalizačním seznamu* | nejvyšší počet položek v jednom digitalizačním seznamu |
| *Řádků v exportu* | nejvyšší počet řádků v jednom exportu |

Každý limit lze vypnout (*Bez limitu podání*, *Bez denního limitu*, *Bez limitu velikosti
seznamu*, *Bez limitu řádků exportu*). Má-li člověk více rolí, platí nejvyšší limit, nebo žádný,
pokud ho některá role nemá. U limitů návrhů se počítají jen role, které dávají `request.create`;
u limitu seznamu jen role, které dávají `list.create`.

#### Vytvoření nebo úprava role

1. Otevřete *Správa uživatelů* → *Role*.
2. Zvolte *Nová role*, nebo vyberte roli a zvolte *Upravit oprávnění…* (případně *Duplikovat*,
   chcete-li začít z kopie).
3. Vyplňte *Název* (například `kurator-map`; VERA převede písmena na malá a mezery na spojovníky)
   a *K čemu je*. Druhý jazyk doplníte volbami *Přidat anglický název* a *Přidat anglický popis*.
4. Zaškrtněte oprávnění a u každého vyberte rozsah.
5. Nastavte limity.
6. Před uložením VERA vypíše změnu a **koho zasáhne hned**: kdo jaká oprávnění získá a ztratí.
   Zvolte *Vytvořit roli* nebo *Uložit roli*.

![Editor rolí s oprávněními, rozsahy a limity](images/role-editor.png)
*Editor rolí: oprávnění seskupená podle oblastí, rozsah u každého oprávnění, limity dole.*

Nová role nic nedělá, dokud ji někomu nedáte nebo ji neuvede mapování přihlášení OpenID Connect.

#### Smazání role

Vyberte roli a zvolte *Smazat…*. VERA nejdřív ukáže, kdo ji drží a co si každý ponechá, a která
mapování přihlášení ji uvádějí. Držitelé ztratí, co jim dávala jen tato role; mapování, které ji
uvádí, přestane cokoli dávat, dokud ho v *Pluginech* nezměníte (instance zobrazí varování). Smazání
se odmítne, pokud by pak nikdo nemohl spravovat přístup.

### 2.3 Uživatelé

#### Jak se lidé objevují

- Lidé s knihovním účtem se objeví sami při **prvním přihlášení** přes OpenID Connect. Dostanou
  výchozí roli tohoto způsobu přihlášení a to, co dají jeho mapování.
- Lidé bez něj dostanou **místní účet**: vytvoříte ho vy, nebo si ho vytvoří sami, je-li zapnutá
  registrace.
- **Agenti** jsou pluginy, které navrhují jako člověk (pod *Agenti*). Vznikají se svým pluginem a
  nikdy se nepřihlašují.

Kdo nemá žádnou roli, vidí jen *Zatím nemáte přístup* a v pohledu *Uživatelé* je uveden jako
*Zatím bez role*. Dejte mu roli (alespoň *Čtenář*).

#### Jak se role drží

| Na obrazovce | Význam |
|---|---|
| *ručně* | dali jste ji v *Správě uživatelů* |
| *namapováno z …* | dal ji způsob přihlášení, jako výchozí roli nebo podle skupiny u poskytovatele |
| *ručně i namapováno* | obojí; není to konflikt: po odebrání ruční role platí namapovaná dál |

Namapované role se řídí poskytovatelem identity a ověřují se při **každém přihlášení**. V *Správě
uživatelů* je měnit nelze: změňte je u poskytovatele, nebo změňte mapování v *Pluginech*. Chcete-li
někomu přístup odebrat hned, pozastavte ho (viz níže); role odebraná u poskytovatele zmizí až při
jeho příštím přihlášení.

#### Přidělení rolí a skupin

1. Otevřete *Správa uživatelů* → *Uživatelé* a vyberte člověka.
2. Zvolte *Role…*, zaškrtněte role, které drží ručně, a *Uložit role*.
3. Zvolte *Skupiny…*, zaškrtněte jeho skupiny a *Uložit skupiny*. Dialog ukáže, co která skupina
   dává (správu, projekty).

#### Vytvoření místního účtu

Jde to jen tehdy, je-li zapnutý způsob přihlášení *Místní účty*.

1. V *Správě uživatelů* zvolte *Nový místní účet*.
2. Vyplňte *Jméno*, *Uživatelské jméno* (jedinečné mezi místními účty), *E-mail* a ručně
   přidělené *Role*.
3. Zvolte *Vytvořit účet*.

Účet vznikne bez hesla a VERA hned pošle na jeho e-mail odkaz pro nastavení hesla (v jazyce
člověka). Odkaz platí **1 hodinu**; kdo ho nestihne, použije na přihlašovacím formuláři *Zapomněli
jste heslo?* a dostane nový. K obojímu musí mít účet e-mail a *Místní účty* zapnutý poštovní kanál;
když e-mail odejít nemůže, VERA to po vytvoření účtu řekne.

#### Propojení dalšího způsobu přihlášení

Jeden člověk se může přihlašovat více způsoby a mít přitom jeden záznam, jednu sadu rolí a jednu
historii.

1. Vyberte člověka a zvolte *Propojit identitu…*.
2. Vyberte *Poskytovatele* (způsob přihlášení) a zadejte *Jeho ID tam* (hodnotu nároku s ID
   uživatele u tohoto přihlášení).
3. Zvolte *Propojit*.

Identita nesmí patřit nikomu jinému. *Odpojit* u identity ji odebere, nikdy však poslední identitu
člověka: toho místo toho pozastavte.

#### Pozastavení a obnovení

*Pozastavit…* u člověka mu okamžitě znemožní přihlášení. Role mu zůstávají, ale nic nedávají;
jeho skupiny, historie i otevřené žádosti zůstávají. *Obnovit* mu vrátí, co měl. Agenta pozastavit
nelze.

### 2.4 Skupiny

Skupina je pojmenovaná množina lidí, například *Kurátoři periodik*. Členství ve skupině může dát:
- správu kategorie (přiděluje se v *Kategoriích*);
- správu žádostí (členství v sadě správy žádostí);
- členství v projektu (v *Projektech*).

Roli nedává nikdy.

1. *Správa uživatelů* → *Skupiny* → *Nová skupina*. Vyplňte název a *K čemu je*, pak *Vytvořit
   skupinu*.
2. Vyberte ji, zvolte *Členové…* a *Uložit členy*. Dialog ukáže, co každý přidaný dostane.
3. Přidělte jí správu kategorií v *Kategoriích*, přidejte ji do sad správy žádostí tady a do
   projektů v *Projektech*.

### 2.5 Správa žádostí

**Správa žádostí** je pojmenovaná množina lidí a skupin, kteří se starají o návrhy **před**
schválením. Které návrhy do ní patří, se nikdy nezadává ručně: odpovídají na to **pravidla správy**,
což jsou instance pluginu (*JqCustody*). Každé pravidlo je podmínka nad návrhem a jedna správa
žádostí, do které vyhovující návrhy zařazuje. Návrh je v každé správě, jejíž pravidlo mu odpovídá.

Samotné členství nic nedává: člen rozhoduje jen s `request.decide` v rozsahu *ve správě* a vidí jen
s `request.read` v rozsahu *ve správě* (obojí mají role *Kurátor* a *Digitalizační kurátor*).
Záznam správy upozorní, když role člena na návrhy nesahají.

**Záložní správa** (český název *Výchozí*, označená jako *záložní*) vzniká při instalaci. Patří do ní
každý návrh, který nezařadilo žádné pravidlo. Nelze ji smazat ani přejmenovat. Bez členů vidí její
návrhy jen držitelé `request.decide` v rozsahu *vše* (správci), proto jí dejte členy.

Nastavení správy žádostí:
1. *Správa uživatelů* → *Správa* → *Nová sada správy žádostí*. Vyplňte název a *Co pokrývá*;
   *Vytvořit správu*.
2. Zvolte *Členové…* a přidejte lidi a skupiny; *Uložit členy*. Dialog u každého člena uvede, zda
   *by rozhodoval(a)*, nebo *by jen viděl(a)*.
3. V *Pluginech* vytvořte instanci *JqCustody*, jejíž *Zařazuje do* je tato správa (viz
   [4.7](#jqcustody-sprava)). Dokud ji žádné pravidlo neuvádí, nic neobsahuje.
4. Dejte členy záložní správě.

Když se změní pravidlo nebo správa, VERA znovu zařadí všechny otevřené návrhy v běhu, který uvidíte
v *Úlohách*. Rozhodnuté návrhy se nikdy nepřesouvají. Přejmenování správy na zařazení nic nemění.

**Smazání správy** (*Smazat…*): VERA nejdřív ukáže, kolik otevřených návrhů obsahuje, kolik z nich
padne do záložní a která pravidla ji uvádějí. Její návrhy se zařadí znovu; pravidlo, které ji
uvádělo, nic nezařazuje, dokud nevyberete jinou správu (*Pluginy* zobrazí varování).

Po schválení správa žádostí končí: odtud o tom, kdo se o dokument stará, rozhoduje jeho kategorie.

### 2.6 Správa kategorií

Správa kategorií určuje, čí je která schválená práce. Přiděluje se v *Kategoriích*, ne ve *Správě
uživatelů*:

1. Otevřete *Kategorie* a vyberte kategorii.
2. Zvolte *Přidělit správu…*, přidejte lidi (*Přidat člověka…*) nebo skupiny (*Přidat skupinu…*)
   a *Uložit správu*.

Správa kategorie sahá na všechny kategorie pod ní. Správa celého stromu se nepřiděluje: je to role,
jejíž oprávnění mají rozsah *vše*.

---

## 3. Přihlašování

Každá zapnutá instance pluginu druhu **Identita** je jeden způsob přihlášení; přihlašovací stránka
ukazuje jednu položku za každou zapnutou instanci, v jejich pořadí. Přihlášení formulářem (místní
účty) ukáže formulář s uživatelským jménem a heslem; každé jiné tlačítko, které přesměruje k
poskytovateli. Je-li zapnutý jen jeden přesměrovávající způsob, přihlašovací stránka se vůbec
nezobrazí.

*Správa uživatelů* → *Cesty dovnitř* ukazuje zapnuté způsoby přihlášení, kolik lidí se přes ně
přihlašuje, a jejich výchozí roli. *Výchozí role…* ji tam změní; *Upravit v Pluginech* otevře
instanci.

Každá instance identity má kromě nastavení tato pole:

| Pole (editor instance) | Co dělá |
|---|---|
| *Tlačítko na přihlašovací stránce* | text položky v každém jazyce, například *Přihlásit se knihovním účtem* |
| *Pořadí na přihlašovací stránce* | její místo mezi způsoby přihlášení |
| *Nárok s ID uživatele* | nárok, který identifikuje člověka; **pevný, jakmile se přes něj někdo přihlásí** |
| *Nový uživatel dostane* | výchozí roli při prvním přihlášení, nebo *Žádnou roli: uvidí „zatím nemáte přístup“* |
| *Nároky, které mapuje na role* | mapování, jedno na řádek, `nárok -> role` |
| *Párovat podle e-mailu* | první přihlášení s ověřeným e-mailem existujícího uživatele se připojí k němu |

### 3.1 Místní účty

Instance *Místní účty* (implementace *LocalAccounts*) je přihlášení formulářem pro lidi bez
knihovního účtu a cesta dovnitř pro prvního správce. Může existovat jen jedna.

| Pole | Výchozí | Význam |
|---|---|---|
| *Povolit registraci* | vypnuto | přepínač; zapnuto: kdokoli si na přihlašovací stránce může vytvořit účet (*Vytvořit účet*), ověřený e-mailem |
| *Minimální délka hesla* | 12 | nejkratší heslo přijaté při registraci a změně hesla |
| *Poštovní kanál* | *Poštovní server* | instance doručovacího kanálu, která posílá ověřovací e-maily a e-maily k heslu |

Dodaná instance má text tlačítka *Přihlásit se účtem VERA*, nárok s ID uživatele `username`,
výchozí roli *Čtenář* a párování podle e-mailu vypnuté.

Se zapnutou registrací:
- člověk zadá jméno, e-mail, uživatelské jméno a heslo; účet vznikne neověřený, s výchozí rolí, a
  přihlásit se lze až po otevření odkazu z e-mailu (platí 24 hodin);
- neověřený účet se po 7 dnech smaže;
- VERA omezuje registrace na 5 za hodinu z jedné adresy a 3 za den pro jeden e-mail;
- odpovědi nikdy neprozradí, zda už k e-mailu účet existuje.

Registraci nelze zapnout bez poštovního kanálu a ten musí být zapnutý, aby e-maily odcházely (viz
[SmtpMailer](#smtpmailer-dorucovaci-kanal)).

### 3.2 OpenID Connect (Keycloak, Google, Azure AD…)

Implementace *OidcIdentity* přihlašuje přes libovolného poskytovatele OpenID Connect. Pro každého
poskytovatele vytvořte jednu instanci.

1. **U poskytovatele** vytvořte důvěrného klienta (confidential client) s tokem autorizačního kódu
   (authorization code flow). Adresu pro přesměrování mu doplníte v kroku 6: panel instance ji
   ukazuje jako *URI přesměrování* (`<adresa VERA>/api/login/<id instance>/callback`) s tlačítkem
   *Kopírovat*.
2. **Ve VERA** otevřete *Pluginy*, najděte *OidcIdentity* a zvolte *Nová instance…*.
3. Vyplňte nastavení:

   | Pole | Příklad | Poznámka |
   |---|---|---|
   | *Vydavatel identity* | `https://sso.knihovna.example/realms/knihovna` | URL vydavatele (issuer) |
   | *ID klienta* | `vera` | |
   | *Tajný klíč klienta* | | tajné: po uložení se už nezobrazí |
   | *Požadované rozsahy* | `openid email profile` | výchozí `openid email profile` |
   | *Claim skupin* | `groups` | výchozí `groups`; nárok se seznamem skupin člověka |

4. Vyplňte přihlašovací pole: *Tlačítko na přihlašovací stránce* (v obou jazycích), *Pořadí na
   přihlašovací stránce*, *Nárok s ID uživatele*, *Nový uživatel dostane*, *Nároky, které mapuje
   na role*, *Párovat podle e-mailu* (viz níže).
5. Zvolte *Vytvořit instanci*. Nová instance je **hned zapnutá** a objeví se na přihlašovací
   stránce.
6. Z panelu instance zkopírujte *URI přesměrování* a zadejte ho u poskytovatele.
7. Ověřte ji přihlášením v anonymním okně prohlížeče.

Při každém přihlášení přes poskytovatele VERA převezme jméno a e-mail člověka, takže se změna u
poskytovatele projeví při jeho příštím přihlášení.

**Volba nároku s ID uživatele.** Použijte nárok, který se pro člověka nikdy nemění: `sub`, nebo
`preferred_username` jen tehdy, když se uživatelská jména nikdy nepoužívají znovu. Jakmile se přes
instanci někdo přihlásí, nárok už změnit nelze, protože by se z každého stávajícího uživatele stal
nový.

**Párovat podle e-mailu.** Zapněte jen tehdy, když poskytovatel e-mailové adresy ověřuje. Člověk,
který už ve VERA záznam má (například místní účet), si ho tak při prvním přihlášení přes
poskytovatele ponechá.

### 3.3 Výchozí role a mapování

- **Výchozí role** (*Nový uživatel dostane*): role, kterou člověk dostane při prvním přihlášení přes
  tuto instanci. Změna platí pro první přihlášení od té chvíle; kdo už ve VERA je, si role ponechá.
  S volbou *Žádnou roli* uvidí noví lidé *Zatím nemáte přístup*, dokud jim roli nedáte.
- **Mapování** (*Nároky, které mapuje na role*): jedno na řádek, ve tvaru
  `group <skupina u poskytovatele> -> <role>`, například:

  ```
  group knihovna-zamestnanci -> staff
  group knihovna-kuratori -> curator
  ```

  Mapování se uplatňuje při **každém přihlášení**: namapovaná role platí, dokud platí skupina, a
  zmizí, když člověk ze skupiny u poskytovatele vystoupí. Mezi přihlášeními se nic nemění. Ručně
  přidělených rolí se mapování nikdy nedotkne.

### 3.4 Vypnutí způsobu přihlášení

*Vypnout…* u instance identity nejdřív ukáže, kolik lidí se přes ni přihlašuje. Po vypnutí zmizí z
přihlašovací stránky; její lidé si ponechají záznamy, ale tudy se nepřihlásí, a role, které
namapovala, jim zůstanou do příštího přihlášení jinudy.

**Poslední zapnutý způsob přihlášení nelze vypnout ani smazat**, aby se nikdo nezamkl venku.
Nejdřív zapněte jiný.

---

## 4. Pluginy

Vše, co VERA potřebuje od okolního světa, je plugin: čtení katalogu, kontrola v Krameriovi,
přihlašování, posílání pošty, zařazování návrhů, navrhování kategorií, sestavování seznamů.

### 4.1 Druhy, implementace a instance

- **Druh** je práce, kterou plugin dělá (například *Katalogový adaptér*).
- **Implementace** je kód, který ji dělá, ve verzích (například *AlephOaiCatalogAdapter*).
- **Instance** je jedno nastavené použití implementace (například *MZK Aleph MZK01*) s nastavením,
  tajnými údaji, spouštěči a vlastními nastaveními VERA. Více instancí jedné implementace může běžet
  vedle sebe, například jedna pro každou katalogovou bázi.

Nic neběží, dokud instance neexistuje a není zapnutá.

| Druh | Jeho práce | Dodávaná implementace |
|---|---|---|
| *Identita* | způsob přihlášení | *LocalAccounts*, *OidcIdentity* |
| *Vstup* | způsob zadávání položek v dialogu návrhu | *EntryLink* (odkaz z portálu) |
| *Identifikátor* | jeden typ identifikátoru | — |
| *Sběrač* | nachází nové dokumenty a navrhuje je | — |
| *Katalogový adaptér* | čte katalogové záznamy: počty stran, druh dokumentu, jednotky | *AlephOaiCatalogAdapter* |
| *Zdroj vlastností* | dodá hodnotu, když ji katalog nemá | *ShelfMarkToSize* |
| *Registr* | zjišťuje, zda už někde existuje digitalizát | *KrameriusRegistry*, *RDCZ* |
| *Validace* | ověřuje, že je záznam dost úplný k digitalizaci | *MarcComparator* |
| *Omezení* | zakazuje digitalizaci (autorské právo, embargo) | *JqRestriction* |
| *Správa* | zařazuje návrhy do správ žádostí | *JqCustody* |
| *Klasifikátor* | navrhuje kategorii, do které se návrh schválí | *MaterialType* |
| *Generátor seznamů* | sestavuje digitalizační seznam pro záměr | *PriorityThenMix* |
| *Odkaz* | převede vložený PID nebo adresu prohlížeče na kanonický odkaz | *KrameriusLink* |
| *Detektor zveřejnění* | najde, kde byla digitalizovaná položka zveřejněna | *KrameriusPublicationDetector* |
| *Zpráva* | kam *Napsat…* předá konverzaci | *MailtoMessage* |
| *Doručovací kanál* | kam mohou hooky posílat: e-mail, chat, webhook, soubor | *SmtpMailer* |
| *Exportní profil* | pojmenovaný výběr exportních polí a voleb formátu | *CsvExport*, *XlsxExport* |

Druhy označené „—“ nemají v dodávaných pluginech implementaci.

Instance běží na **spouštěče**: *při návrhu*, *při příjmu*, *při změně záznamu*, *podle plánu*, *na
požádání*, *při přihlášení*, *při události*. Nová instance dostane všechny spouštěče, které její
verze přijímá, kromě plánu, který přidáte v *Plánech spouštění*.

### 4.2 Stránka Pluginy

*Pluginy* uvádějí implementace podle druhu, v pořadí, v jakém na ně dokument narazí, a u každé její
instance. Filtry: *Druh*, *Stav* (*Zapnuté*, *Vypnuté*). Výběrem implementace otevřete její panel
(nainstalované verze, kontrakt, kdo ji podepsal, co deklaruje); výběrem instance panel instance:
nastavení (tajné údaje jen jako nastavené), *Kdy běží*, plány, *Nedávné běhy* a akce instance.

![Stránka Pluginy s otevřeným panelem instance](images/plugins-page.png)
*Pluginy: implementace seskupené podle druhu; panel instance Alephu se stavem zrcadla.*

### 4.3 Vytvoření a nastavení instance

1. V *Pluginech* najděte implementaci a zvolte *Nová instance…*.
2. Vyplňte *Název* (v obou jazycích); pod ním se vypisují běhy instance.
3. Vyplňte pole v části *Nastavení*. Povinná pole jsou označena, nepovinná mají poznámku
   *nepovinné*. Nápověda pod polem uvádí příklad.
4. Podle druhu vyplňte nastavení VERA:
   - *Katalogové báze* (zdroj vlastností, validace, omezení, klasifikátor, správa): báze, na které se
     instance vztahuje, oddělené mezerami (`MZK01 MZK03`). Prázdné čte všechny záznamy. S vyplněnými
     bázemi VERA instanci u záznamů jiných bází nevolá, takže výraz napsaný pro katalogizaci jedné
     báze se nepoužije na jinou;
   - *Limit požadavků*: jak často smí volat vnější systém; prázdné ponechá výchozí limit VERA, 300
     požadavků za 5 minut;
   - *Pořadí* (identita, zpráva, klasifikátor): pořadí na přihlašovací stránce, v dialogu
     *Napsat…* nebo mezi klasifikátory (vyhrává první návrh);
   - *Úrovně toho, co dodává* (zdroj vlastností, katalogový adaptér): priorita jeho hodnot; vyhrává
     nejvyšší úroveň s hodnotou a ručně zadaná hodnota (úroveň 100) má přednost před každým
     pluginem;
   - *Počítá se jako existující digitalizát* (registr): které stavy v registru znamenají digitalizát;
   - *Zařazuje do* (správa): správa žádostí, do které zařazuje;
   - *Nabízet v* (exportní profil): stránky, jejichž nabídka *Exportovat…* ho nabízí;
   - přihlašovací pole (identita), viz [3](#3-prihlasovani).
5. Zvolte *Vytvořit instanci*. Nová instance je zapnutá a poběží od svého dalšího spouštěče.

Instanci změníte tak, že ji otevřete, zvolíte *Upravit nastavení…* a pak *Uložit*. Změna platí od
dalšího běhu instance.

**Tajné údaje** (hesla, tajné klíče klientů) se do prohlížeče nikdy neposílají. Při pozdější úpravě
pole ukazuje *••• nastaveno: nechte prázdné, chcete-li ho ponechat*; necháte-li ho prázdné, uložená
hodnota zůstane.

Editor pole nabízí podle jejich druhu: přepínač ano/ne, výběr z pevných hodnot (například TLS u
*SmtpMailer*), výběr instance (*Poštovní kanál*), tabulku (*Sloupce* exportu, mapovací tabulky) s
výběrem exportních polí, a u výrazu jq seznam polí žádosti a dokumentu, která výraz může číst.
*JqCustody* má navíc *Vyzkoušet*: zadejte *ID dokumentu k vyzkoušení* a VERA řekne, zda by pravidlo
žádost zařadilo (*Odpovídá: žádost by byla zařazena do …*), nebo *Neodpovídá*.

VERA nastavení kontroluje **při uložení** a uložení odmítne, když je povinné pole prázdné (hláška
uvede jeho popisek), hodnota není platná (číslo, výběr, výraz jq), název už má jiná instance téže
implementace nebo implementace další instanci nepovoluje.

### 4.4 Zapnutí, vypnutí, smazání

- *Vypnout…* nejdřív vypíše, co se zastaví, podle druhu. Například: v katalogovém adaptéru už nepůjde
  při navrhování hledat; návrhy pravidla správy se zařadí znovu; vypnutím posledního klasifikátoru
  zmizí návrh kategorie; vypnutím poslední instance zprávy zmizí *Napsat…* všude; doručovací kanál
  zastaví své hooky, jejichž doručení počkají, až se kanál znovu zapne. Instance si ponechá
  nastavení i historii a její plány se přeskakují, nemažou.
- *Zapnout* ji znovu zapne. Instanci, jejíž verze je postavená pro jiný kontrakt, zapnout nelze
  (VERA 1.0.0 spouští kontrakt 1.x).
- *Smazat…* instanci zastaví natrvalo. Její běhy zůstanou v *Úlohách*, dokud je neodstraní doba
  uchování, a co zapsala, zůstává v historii každého záznamu; její plány se smažou. Chcete-li ji
  zastavit jen na čas, raději ji vypněte.

Poslední zapnutý způsob přihlášení nelze vypnout ani smazat.

### 4.5 Spuštění instance a reset zrcadla

- *Spustit hned* spustí běh okamžitě, pokud je instance zapnutá a přijímá spouštěč *na požádání*.
  Sledujte ho v *Úlohách*. Instance, které běží jen tehdy, když je někdo používá (vstupy,
  generátory seznamů, zprávy), takto spustit nelze.
- *Resetovat…* (katalogové adaptéry) vymaže kurzory instance, takže příští běh čte katalog od
  začátku a znovu vytvoří zrcadlo. Na dokumentech ve VERA se nic nezmění. Použijte, když zrcadlu
  nedůvěřujete nebo byl katalog znovu nahrán.

### 4.6 Nové verze pluginů a podepsané balíčky

Plugin se dodává jako podepsaný balíček `.jar`.

**Instalace nové implementace**
1. V *Pluginech* zvolte *Nahrát kód pluginu…*.
2. Vyberte balíček a zvolte *Přečíst*. VERA přečte jeho popis ještě před instalací a ukáže druh,
   co dodává a čím se nastavuje (*Nastaveno pomocí*).
3. Zvolte *Nainstalovat*. Nic neběží, dokud nevytvoříte instanci.

**Instalace nové verze implementace**
1. Otevřete panel implementace a zvolte *Nahrát novou verzi…*.
2. *Přečíst*: VERA novou verzi porovná s používanou: pravidla, vlastnosti a pole, která přidává
   nebo vyřazuje.
3. Zvolte *Nainstalovat v…*. **Žádná instance se s ní nepřesouvá.**
4. U každé instance ji otevřete a zvolte *Přesunout na v…*. VERA nejdřív vypíše, co se změní
   (*Přidá pole …*, *Odebere pole … i jeho hodnotu*, *Vyřadí …*). Zvolte *Přesunout*. Instance
   poběží na nové verzi od dalšího běhu.

Vyřazení pravidla validace je podstatné: vady podle něj se už nehlásí, takže schválení, která se ho
týkala, nic nepokrývají. Před přesunem si seznam přečtěte.

**Podpisy a důvěra.** VERA nainstaluje jen balíček, jehož každá položka je podepsaná jedním
**důvěryhodným** podepisovatelem. Obrazy důvěřují certifikátu klíče, kterým jsou podepsány dodávané
pluginy (klíči MZK). Další podepisovatele přidává nasazení (`VERA_PLUGIN_TRUSTED_CERTIFICATES`,
v Helmu `trustedCertificates`), ne aplikace: viz [INSTALLATION.md, Plugin signing](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#plugin-signing). Panel
implementace ukazuje *podepsal …*. Testovací klíč z repozitáře se odmítá, pokud ho nasazení výslovně
nepovolí, a to jen pro vyzkoušení VERA.

Nahrání se odmítne, když soubor není `.jar`, nemá popis pluginu pro VERA, patří jinému pluginu, je
to už nainstalovaná verze nebo ho nepodepsal důvěryhodný podepisovatel.

### 4.7 Dodávané pluginy a jejich nastavení

Popisky polí odpovídají editoru instance. *Tajná* pole se po uložení nezobrazují.

#### AlephOaiCatalogAdapter — Katalogový adaptér

Čte záznamy z báze Alephu přes OAI-PMH a udržuje **zrcadlo**, ve kterém VERA vyhledává. Dodává počet
stran, druh dokumentu, signaturu, název a jednotku; rozpoznává ČNB, ISSN, ISBN a signatury; čte
odkazy vložené z katalogu. Spouštěče: při návrhu, při příjmu, podle plánu, na požádání. Jedna
instance na bázi.

**Počet stran** čte z pole `300 $a` tak, jak se katalogizuje: `245 s.`, `245 stran`, `[16] s.`
(nečíslované) jako uvedený počet; listy (`24 l.`, `24 list.`, `24 listů`) a mapy (`1 mapa`) jako dvě
strany za list; rozsah `s. 51-58` jako 8; části se sčítají (`114 s., [8] s. obr. příl.` = 122;
`XII, 245 s.` = 257). Co je za `:` nebo `;` (ilustrace, rozměr), se nepočítá. Svazky (`3 sv.`) a
nestránkované dokumenty počet stran nemají; doplní ho kurátor ve *Validaci*.

**Hledání** v zrcadle (dialog návrhu) potřebuje alespoň 3 znaky a vrací nejvýše 50 výsledků, přesnou
shodu s ID záznamu vždy první.

| Pole | Povinné | Význam |
|---|---|---|
| *URL koncového bodu OAI-PMH* | ano | například `https://aleph.knihovna.example/OAI` |
| *Základ katalogu* | ano | prefix identifikátorů, například `MZK01` |
| *Sada OAI* | ne | sada, která se zrcadlí; pro MZK `MZK01-VDK` |
| *URL veřejného katalogu* | ne | základ prohlížeče záznamů, aby VERA rozpoznala odkazy vložené z katalogu |
| *Časový limit požadavku* | ne | například `30s` |

Plán zrcadlení popisuje oddíl [5.1](#51-katalog).

#### KrameriusRegistry — Registr

Zjišťuje, zda je dokument v Krameriovi už digitalizovaný. Spouštěče: při návrhu, při příjmu, podle
plánu. Jedna instance na každý Kramerius.

| Pole | Povinné | Význam |
|---|---|---|
| *URL API* | ano | API Krameria |
| *URL prohlížeče* | ano | veřejný prohlížeč, pro odkazy |
| *Časový limit požadavku* | ne | například `30s` |

*Mapování registru* určuje, které hlášené stavy se počítají jako existující digitalizát: ve výchozím
stavu *published* ano, *(absent)* ne. Digitalizát nic neblokuje; je to informace pro toho, kdo
rozhoduje.

#### RDCZ — Registr

Vyhledává existující digitalizát v Registru digitalizace. Spouští se při návrhu, příjmu a podle plánu.
Záznam registru je označen názvem instance; stavy se mapují podle stavů, které registr vrací.

#### MarcComparator — Validace

Klient samostatné aplikace MARC comparator, která porovnává záznamy s jinými katalogy (SKC, ČNB).
Deklaruje pravidla *Slabá shoda s jiným katalogem* a *Odkazy Krameria jsou platné*. Spouštěče: při
příjmu, podle plánu, na požádání.

| Pole | Povinné | Význam |
|---|---|---|
| *URL API* | ano | služba porovnávače |
| *E-mail účtu* | ano | servisní účet |
| *Heslo účtu* | ano, tajné | |
| *Mapování základu katalogu* | ne | kódy služby na katalogové báze, například `MZK01=BOA001` |
| *Práh slabé shody* | ne | skóre pod touto hodnotou je slabá shoda, například `0.7` |
| *Čekání mezi požadavky* | ne | například `1s` |
| *Interval kontroly* | ne | například `5s` |

#### JqRestriction — Omezení

Pravidlo jq nad dokumentem může zakázat digitalizaci. Když podmínka vrátí `true`, VERA zobrazí
text pro žadatele a interní důvod pro kurátory. Příklad omezení: záznam obsahuje hodnotu
„nelze digi“.

#### JqCustody — Správa

Jedna instance je jedno pravidlo: podmínka v jazyce jq nad návrhem a správa žádostí, do které
vyhovující návrhy zařazuje (*Zařazuje do*, výběr ze správ ve *Správě uživatelů*). Spouštěče: při
návrhu, při změně záznamu. Pravidlo vyzkoušíte na skutečném dokumentu tlačítkem *Vyzkoušet* (viz
[4.3](#43-vytvoreni-a-nastaveni-instance)).

| Pole | Povinné | Význam |
|---|---|---|
| *Výraz umístění* | ano | výraz jq; návrh vyhovuje, když výraz vrátí `true` |

Výraz čte `.request` (`projectName`, `reason`, `batchId`, `requesterId`, …) a `.document`
(`catalogId`, `title`, `type`, `shelfMark`, `unit`, `properties`, `registryRecords`, …). Příklady:

```
.request.projectName == "Kramerius pro školy"
.document.type == "periodical"
.document.catalogId | startswith("MZK03")
```

*Katalogovými bázemi* omezte pravidlo na báze, pro které je napsané.

#### KrameriusLink — Odkaz

Převede ID nebo adresu stránky prohlížeče Krameria na kanonický odkaz. Nastavení obsahuje
*Adresa prohlížeče Krameria*.

#### KrameriusPublicationDetector — Detektor zveřejnění

Při běhu podle plánu hledá zveřejněné dokumenty v Krameriovi a nastaví jejich odkaz. Nastavení
obsahuje *URL API*, *URL prohlížeče* a nepovinný *Časový limit požadavku*.

#### MaterialType — Klasifikátor

Navrhuje kategorii podle druhu dokumentu. Spouštěč: při návrhu.

| Pole | Povinné | Význam |
|---|---|---|
| *Mapovací tabulka* | ano | řádky *Typ dokumentu* → *Kategorie* (list vybraný ze stromu); VERA nabídne typy, které už dokumenty mají, například `BK` |

Nejdřív vytvořte kategorie. Je-li klasifikátorů více, rozhoduje *Pořadí*; vyhrává první návrh.

#### ShelfMarkToSize — Zdroj vlastností

Doplňuje vlastnost `size` podle signatury. Nejdřív v *Vlastnostech* definujte vlastnost `size` jako
*Jedna z hodnot* (například `A5, A4, A3, A2, folio`). Spouštěče: při příjmu, při změně záznamu,
podle plánu.

| Pole | Povinné | Význam |
|---|---|---|
| *Mapovací tabulka* | ne | položky `prefix -> velikost` oddělené čárkami, například `II -> A3, III -> A4`; vyhrává nejdelší shodný prefix |
| *Úroveň vlastnosti* | ne | úroveň jeho hodnot, výchozí 50 |

#### PriorityThenMix — Generátor seznamů

Plní digitalizační seznam pro záměr: podle priority, potom podle stáří žádosti, v rámci rozložení
kategorií záměru. Stačí jedna instance. Spouštěč: na požádání (tlačítko *Vygenerovat* v
*Digitalizačních seznamech*).

| Pole | Povinné | Význam |
|---|---|---|
| *Přeplnění* | ne | kolik stran nad cílem podílu váží jako jedna chybějící strana: `1` vezme to, co je nejblíž, `0` cíl nikdy nepřekročí, `100` raději přeplní, než aby chybělo |

Není-li zapnutý žádný generátor seznamů, tlačítko *Vygenerovat* zmizí.

#### SmtpMailer — Doručovací kanál

Posílá e-maily: ověřovací e-maily a e-maily k heslu, hooky, oznámení pohledů. Dodaná instance je
*Poštovní server*, vypnutá, dokud ji nenastavíte. Spouštěč: při události.

| Pole | Povinné | Význam |
|---|---|---|
| *SMTP server* | ano | například `mail.knihovna.example` |
| *Port SMTP* | ne | výchozí `587` |
| *Adresa odesílatele* | ano | adresa *Od* |
| *Použít TLS* | ne | výběr: `starttls` (výchozí, port 587), `tls` (port 465) nebo `none` |
| *Uživatelské jméno SMTP* | ne | když server vyžaduje přihlášení |
| *Heslo účtu* | ne, tajné | |
| *Časový limit požadavku* | ne | výchozí `30s` |
| *Adresa pro odpověď* | ne | |

1. Otevřete *Poštovní server*, zvolte *Upravit nastavení…*, vyplňte pole a *Uložit*.
2. *Zapnout*.
3. Vyzkoušejte ho: vytvořte hook a použijte *Vyzkoušet…* (viz [7](#7-hooky-a-oznameni)), nebo
   u místního účtu s e-mailem použijte *Zapomněli jste heslo?*.

Panel instance ukazuje hooky, které přes ni posílají. *SmtpMailer* umí přikládat soubory: hook s
připojeným exportním profilem pošle export jako přílohu (viz [7.2](#72-vytvoreni-hooku)).

#### MailtoMessage — Zpráva

*Napsat…* u záznamu otevře vlastní poštovní program uživatele s připravenou zprávou žadatelům,
vedoucímu projektu nebo autorovi seznamu. VERA si z konverzace nic neuchovává. Dodaná instance je
*Pošta*, vypnutá. Spouštěč: na požádání.

| Pole | Povinné | Význam |
|---|---|---|
| *Kopírovat odesílatele* | ano | přepínač; zapnuto pošle kopii pisateli |

Zapněte ji, aby se *Napsat…* objevilo.

#### EntryLink — Vstup

Umožní vnějšímu portálu (například online katalogu) odkázat do VERA a navrhnout dokument. Jedna
instance na portál.

| Pole | Povinné | Význam |
|---|---|---|
| *Povolené zdroje* | ano | jeden zdroj (origin) na řádek, například `https://portal.knihovna.example` |
| *Parametr záznamu* | ne | parametr dotazu portálu, například `recordId` |

#### CsvExport, XlsxExport — Exportní profil

Exportní profil je pojmenovaný výběr polí nabízený v *Exportovat…*. Dodané: *Pro skenování* (CSV,
nabízený v *Digitalizačních seznamech*: signatura, čárový kód, název, svazek, strany,
řazeno podle signatury) a *Přehled* (XLSX: název, kategorie, priorita, projekt, stav, strany, seznam). Spouštěč:
na požádání.

| Pole | Povinné | Význam |
|---|---|---|
| *Sloupce* | ano | tabulka: v každém řádku *Pole* (vybrané ze seznamu exportních polí, například `document.title`) a případný *Nadpis* |
| *Řadit podle* | ne | exportní pole, podle kterého se řádky seřadí, například `iteration.shelfMark` |

*Nabízet v* vybírá stránky: *Digitalizace*, *Žádosti*, *Validace*, *Úlohy*, *Digitalizační
seznamy*. Export pro skenování patří do *Digitalizačních seznamů*, aby kurátoři nejdřív sestavili
seznam. Počet řádků omezuje limit *Řádků v exportu* uživatele.

---

## 5. Katalog, kategorie a vlastnosti

### 5.1 Katalog

VERA čte dokumenty z knihovního katalogu přes katalogový adaptér. Adaptér sám vyhledávat neumí: VERA
hledá v **zrcadle** katalogu, které aktualizuje plán spouštění.

1. Pro každou bázi Alephu vytvořte jednu instanci *AlephOaiCatalogAdapter* (viz
   [4.7](#alephoaicatalogadapter-katalogovy-adapter)).
2. V *Plánech spouštění* zvolte *Nový plán*: instance, název například *MZK01 — zrcadlo katalogu*,
   každou 1 hodinu a v *Pokud předchozí běh ještě běží* zvolte *Tento běh vynechat*.
3. První běh sledujte v *Úlohách*. Přečte celou sadu; další běhy čtou jen změny. Než doběhne,
   vyhledávání najde jen to, co už bylo přečteno, a je vhodné to všem oznámit
   [systémovým oznámením](#75-systemove-oznameni).

**Kolik to trvá a kolik místa zabere.** Rychlost určuje Aleph, ne VERA: OAI-PMH vydává záznamy po
stránkách jednu za druhou. Na testu MZK se MZK01 (asi 1,7 milionu záznamů) načítal rychlostí 40–50
záznamů za sekundu, tedy **asi 10 hodin**; MZK03 následuje. Zrcadlo zabere v databázi asi 2,3 kB na
záznam, pro MZK01 **asi 4 GB**; s tím počítejte při volbě velikosti úložiště databáze. Další běhy
každou hodinu trvají minuty.

Panel instance ukazuje *Zrcadlo: N záznamů, synchronizováno …* nebo *Zrcadlo: zatím
nesynchronizováno*.

Instalační data pro MZK mohou dodat katalogové instance s pozastavenými plány. Důvod
pozastavení se zobrazuje v řádku plánu; před obnovením ověřte, zda se první běh dokončil.

Jiný knihovní systém potřebuje vlastní plugin katalogového adaptéru; jak ho napsat, popisuje rozhraní
pluginů v repozitáři ([rozhraní pluginů](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/plugin-api.md)).

### 5.2 Kategorie

Kategorie jsou linie práce: strom, do kterého se třídí veškerá schválená práce a který dělí
rozložení a plány.

- *+ Kategorie nejvyšší úrovně* vytvoří kategorii na nejvyšší úrovni; *+ Podkategorie* pod vybranou
  kategorií.
- Dokumenty jsou jen v **listech**. List s dokumenty nemůže mít podkategorii; použijte *Rozčlenit…*,
  které vytvoří podkategorii a dokumenty do ní přesune.
- *Upravit…* kategorii přejmenuje nebo přesune i se vším pod ní. Přesunutá kategorie začíná bez
  podílu v jakémkoli rozložení; kde byla, zůstane její podíl nepřidělený.
- *Smazat…* odstraní prázdný list, na který se nevztahuje žádný záměr.
- *Přidělit správu…* přidělí správu kategorie (viz [2.6](#26-sprava-kategorii)).

Názvy kategorií se ukládají v obou jazycích. Kategorie pro nastavení pluginů (tabulka *MaterialType*)
vybíráte přímo ze stromu.

### 5.3 Vlastnosti

*Vlastnosti* uvádějí údaje vedené o dokumentech a pokusech o digitalizaci. Počet stran, druh
dokumentu, signatura a název jsou **předdefinované**: lze je upravit, nikdy ne smazat. Katalogové
údaje se opravují v katalogu a znovu načítají volbou *Znovu zkontrolovat*; ručně se nezadávají
(výjimkou je počet stran).

Definice vlastnosti:
1. *Vlastnosti* → *Nová vlastnost…*.
2. Vyplňte:

   | Pole | Význam |
   |---|---|
   | *Klíč* | malá písmena, číslice a `_`, začíná písmenem; nikdy se nemění a nikdy se nepoužije znovu |
   | *Název anglicky*, *Název česky* | |
   | *Čeho se týká* | *Dokument* (platí, ať se dělá jakýkoli pokus, například rozměr) nebo *Jeden pokus* (například použitý skener) |
   | *Typ* | *Text*, *Číslo* (s *Jednotkou*), *Ano / ne*, *Datum* nebo *Jedna z hodnot* (s *Hodnotami* v obou jazycích) |
   | *Seznam* | záznam může mít více hodnot |
   | *Viditelnost* | *Veřejná* (čte se všude, kde je její záznam, i v *Mých dokumentech*) nebo *Interní* |
   | *Lze zadat ručně* | a *Úroveň ruční hodnoty* |

3. *Vytvořit vlastnost*. VERA vytvoří oprávnění `property.<klíč>.edit`.
4. Ve *Správě uživatelů* přidejte toto oprávnění do rolí lidí, kteří ji budou zadávat.

Smazání vlastnosti odstraní její hodnoty, její oprávnění ze všech rolí a podmínky na ni v pohledech
a záměrech; VERA je nejdřív vypíše. Její klíč se už nikdy nepoužije.

---

## 6. Validace a jejich pravidla

Než dokument půjde ke skenování, VERA ho zkontroluje. Kontroly jsou pluginy:

| Druh | Co dělá | Dodávaný |
|---|---|---|
| *Validace* | hledá **vady**: záznam, který není dost úplný k digitalizaci. Kurátoři je přijímají nebo zamítají ve *Validaci*. | *MarcComparator* |
| *Omezení* | **zakazuje** digitalizaci podle pravidla. Zrušit ho může jen správce. | *JqRestriction* |
| *Registr* | hlásí existující digitalizát; nic neblokuje | *KrameriusRegistry*, *RDCZ* |

Pluginy validace a omezení vady hledají, nikdy je neopravují. Vada odkazuje na katalogový záznam,
který se opraví v katalogu a znovu načte volbou *Znovu zkontrolovat* u dokumentu.

Jako správce:
- **nastavujete instance** (viz [4.7](#marccomparator-validace)) a každou omezíte na *Katalogové
  báze*, pro které jsou její pravidla napsaná;
- **čtete pravidla**, která implementace deklaruje, v jejím panelu v části *Pravidla*. Kód pravidla
  zůstává mezi verzemi stejný, takže schválení, která se ho týkají, zůstávají platná;
- **plánujete opakované kontroly**: instance validace nebo registru s plánem spouštění znovu
  zkontroluje dokumenty, které jsou ještě ve hře (s otevřenou žádostí nebo s nezveřejněným pokusem);
- **opatrně přesouváte instance na nové verze**: vady vyřazeného pravidla se už nehlásí a schválení,
  která se ho týkala, nic nepokrývají (viz [4.6](#46-nove-verze-pluginu-a-podepsane-balicky));
- **rušíte omezení**, které na dokument nesedí: v *Digitalizaci* otevřete dokument, *Další* →
  *Zrušit omezení…*, uveďte důvod a zvolte *Zrušit omezení*. Když opakovaná kontrola omezení už
  nenajde, zmizí samo.

Vypnutím validace přestanou její pravidla běžet při příjmu; vady, které už našla, zůstávají.
Vypnutím omezení přestane zakazovat cokoli nového; co už zakázalo, zůstane zakázané, dokud to
opakovaná kontrola nezruší nebo omezení nezrušíte vy.

---

## 7. Hooky a oznámení

### 7.1 Co je hook

**Hook** pošle zprávu na pevně dané místo, když se ve VERA něco stane: odebírá jednu nebo více
**událostí**, volitelně zúžených podmínkou, a posílá přes jeden **doručovací kanál** (instanci pluginu
druhu *Doručovací kanál*; ve verzi 1.0.0 *SmtpMailer*, e-mail) příjemci, s vlastním seskupováním a
opakováním.

Události, které lze odebírat:

| Skupina | Události |
|---|---|
| *Žádosti* | `request.created`, `request.approved`, `request.declined`, `request.held` |
| *Dokumenty* | `iteration.ingested`, `iteration.ingest_failed`, `iteration.verdict_accepted`, `iteration.verdict_denied`, `iteration.verdict_revoked`, `iteration.restricted`, `iteration.reclassified`, `iteration.cancelled`, `iteration.not_digitizable`, `iteration.listed`, `iteration.digitized`, `iteration.published`, `iteration.link_added`, `iteration.link_changed`, `iteration.link_made_primary`, `iteration.link_removed` |
| *Záznamy* | `document.relinked`, `document.property_changed`, `iteration.property_changed`, `document.registry_changed` |
| *Seznamy* | `list.created`, `list.dates_moved`, `list.started_early`, `list.started`, `list.marked_done`, `list.deleted` |
| *Úlohy* | `run.finished`, `run.failed` |

Změny nastavení, které dělají správci, nejsou událostmi pro hooky; zapisují se do auditní stopy
(viz [9](#9-auditni-stopa-a-pozorovatelnost)).

### 7.2 Vytvoření hooku

Nejdřív potřebujete zapnutý doručovací kanál (*Poštovní server*).

1. *Hooky* → *Nový hook…*.
2. *Název*.
3. *Kdy*: vyberte události.
4. *Jen když* (nepovinné): podmínka zadaná filtry stránky, která uvádí předmět události, například
   *kategorie pod Periodiky* u událostí dokumentů.
5. *Posílat přes*: doručovací kanál. Přijímá-li kanál soubory (*SmtpMailer* ano), můžete *Připojit
   exportní profil*: hook pak ke zprávě přiloží export předmětu události, například u `list.started`
   CSV *Pro skenování* se všemi dokumenty seznamu.
6. *E-mailová adresa nebo příjemce*: pevná adresa, kam hook posílá, například společná schránka
   oddělení. Nebo zaškrtněte *Příjemce je uživatel VERA, který si tento e-mail může vypnout* (*Volba
   příjemce*, jen u e-mailových kanálů): hook pak píše člověku, který podal žádost, jíž se událost
   týká, a vy vyplníte *Název v předvolbách uživatele* (například *Dejte mi vědět, až se o mé žádosti
   rozhodne*) a *Pro příjemce ve výchozím stavu zapnuto*. Každý příjemce si hook může vypnout ve
   svých předvolbách. U událostí žádostí píše žadateli dané žádosti, u událostí dokumentů všem, kdo
   o dokument žádají; každý dostane vlastní e-mail ve svém jazyce.
7. *Zpráva*: text s veřejnými zástupnými symboly, například `{title}`, `{decision}`,
   `{public_text}` a `{link}`.
8. *Načasování*: *Posílat každou událost hned*, nebo *Počkat na další* s *Klidová pauza · min*,
   *Nejdelší čekání · min* a *Spojovat podle* (*příjemce* nebo *všechny události*).
9. *Když doručení selže*: *Pokusy* (1–10) a *Čekání mezi pokusy*: *Pevně · 5 min* nebo *Rostoucí ·
   1, 2, 4… min*.
10. *Náhled a odeslání zkoušky…* ukáže *Veřejný náhled* a *Odeslat zkoušku* pošle ukázku; zkouška
    hook neuloží ani nepřidá do historie doručování.
11. *Vytvořit hook*.

![Editor hooku s událostmi, příjemcem, zprávou a opakováním](images/hook-editor.png)
*Editor hooku: události, podmínka, kanál, volba příjemce, načasování a opakování.*

Hook posílá jen veřejné znění: interní důvody ani tajné údaje kanálu se nepřikládají.

**Data zprávy.** Každé doručení nese dokument JSON (`schema: vera.hook/1`) s událostmi; webhook nebo
soubor ho dostanou celý, e-mail z něj vyplní šablonu. U události seznamu obsahuje seznam a **každý
jeho dokument** (ID v katalogu, svazek, název, typ, signaturu, identifikátory, strany, vlastnosti,
kategorii, prioritu, projekt), takže příjemce nemusí do VERA volat zpět. Popis je v repozitáři,
[popis hooků v repozitáři](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/hooks.md).

**Doručovací kanály.** Verze 1.0.0 dodává jediný kanál, *SmtpMailer* (e-mail, i s přílohami). Druh
pluginu *Doručovací kanál* je připraven i pro webhook (VERA u něj vyžaduje adresu `https://`), SFTP,
sdílenou složku nebo chat; takový kanál je samostatný plugin podle rozhraní pluginů
([rozhraní pluginů](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/plugin-api.md)). Jak se tím VERA připojí k digitalizační lince, popisuje
dokument *VERA v digitalizační lince*.

### 7.3 Péče o hooky

*Hooky* uvádějí každý hook se sloupci *Spouští se při*, kanálem a stavem; filtrovat lze podle *Kanál*
a *Stav* (*Aktivní*, *Pozastavené*, *Vyžaduje pozornost*). Podrobnosti hooku ukazují odběr, příjemce,
načasování, opakování, veřejný náhled a *Doručování* s pokusy za posledních 7 dní.

| Situace | Co udělat |
|---|---|
| doručení **se vzdalo** (vyčerpalo pokusy) | odstraňte příčinu (adresu, poštovní server) a zvolte *Zopakovat* nebo *Zopakovat vše*; nebo *Zahodit…* |
| doručení **čekají** na seskupení | *Odeslat hned* je pošle okamžitě |
| hook obtěžuje nebo je špatně | *Pozastavit…* s důvodem; události během pozastavení se později neodešlou. *Obnovit* začne další událostí |
| hook už není potřeba | *Smazat…*; historie doručování zůstane po dobu uchování |
| kanál je vypnutý | doručení čekají; pokračují, až se kanál znovu zapne |

Historie doručování se uchovává 30 dní. Doručení, které se vzdalo, zůstává, dokud se nezopakuje nebo
nezahodí.

### 7.4 Nastavení oznámení

Co lidé dostávají, si zčásti volí sami:
- **E-maily z hooků**: v *Předvolby → Oznámení* si každý zapne či vypne hooky adresované uživatelům,
  jednotlivě nebo všechny najednou (*Bez e-mailů z hooků*); *Neposílat oznámení* potlačí vše. Každý
  e-mail z hooku obsahuje odkaz na tyto volby.
- **Uložené pohledy**: lidé si ukládají filtry jako pohledy a u každého volí, zda chtějí oznámení v
  prohlížeči, nebo přes doručovací kanál. Jako správce spravujete **systémové pohledy** na stránce
  *Systémové pohledy*: sdílené filtry a kdo je vidí; vytvářejí se z lišty filtrů dané stránky.
- **Oznámení v prohlížeči** fungují, jen pokud má nasazení klíče VAPID ([INSTALLATION.md, Secrets](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#secrets)).
  Každý si je ověří v *Předvolby → Uložené pohledy* tlačítkem *Poslat zkušební oznámení*. Když se
  klíče VAPID změní, prohlížeč se při příštím otevření VERA zaregistruje znovu.
- **Konec úloh**: systémový pohled *Moje dokončené úlohy* upozorní každého na konec úlohy, kterou
  spustil (například exportu), a oznámení nabídne stažení souboru. *Selhalo za 7 dní* a *Dokončené
  ručně spuštěné* jsou pro správce.

### 7.5 Systémové oznámení

*Systémové oznámení* (položka v bočním panelu, oprávnění `announcement.manage`, které má role
*Správce*) je jedno oznámení pro všechny: pruh nad obsahem každé stránky a na přihlašovací stránce.
Hodí se pro plánovanou odstávku, poruchu nebo dobu, kdy se katalog teprve načítá.

1. Otevřete *Systémové oznámení*.
2. Vyplňte *Text oznámení* česky a doplňte angličtinu; je-li vyplněn jen jeden jazyk, ukáže se
   všem.
3. Zvolte *Závažnost*: *Informace*, *Varování* nebo *Odstávka*.
4. Volitelně *Zobrazovat do* (datum a čas); po něm oznámení samo zmizí. Prázdné: do odebrání.
5. *Zveřejnit*. Stránka ukáže, jak oznámení vypadá; ostatním se objeví do několika minut.

Nové zveřejnění nahradí předchozí oznámení; *Odebrat* ho ukončí hned. Lidé oznámení zavřít nemohou.
Zveřejnění i odebrání se zapíše do auditní stopy.

---

## 8. Úlohy a plány spouštění

### 8.1 Úlohy

*Úlohy* uvádějí každý běh na pozadí: zrcadlení katalogu, opakované kontroly, generované seznamy,
příjmy, zařazování do správ, běhy pluginů. Nahoře jsou běhy, které *Běží*, pod nimi *Dokončené*;
filtrovat lze podle *Stav*, *Spouštěč*, *Plugin*, *Spustil(a)* (včetně *Já*) a *Spuštěno*. Kdo nemá `task.read`,
vidí jen své běhy pod *Moje úlohy*.

Běh se otevře v panelu: *Plugin*, *Spouštěč*, *Spuštěno*, *Trvalo*, *Položky* s chybami, *Co
změnil*, *Záznam* (*Stáhnout záznam*) a *Výsledné soubory*.

| Akce | Kdy |
|---|---|
| *Zrušit…* | běžící běh; zastaví se po položce, na které právě je, a co už změnil, zůstává |
| *Spustit znovu* | neúspěšný nebo zrušený běh pluginu; vznikne nový běh, propojený se starým |

Stavy běhu: *Běží*, *Hotovo*, *Hotovo s chybami*, *Selhalo*, *Zrušeno*, *Přeskočeno*.

**Doba uchování.** Běhy se ve výchozím stavu uchovávají 90 dní, neúspěšné a zrušené 365 dní. Změníte
ji volbou *Změnit…* pod seznamem (*Uchovávat běhy*: *Běhy, dny* a *Neúspěšné a zrušené, dny*);
neúspěšné běhy se musí uchovávat alespoň stejně dlouho jako ostatní. Ručně běhy nikdo nemaže. Když
běh vyprší, co změnil, zůstává v historii každého záznamu; zmizí jen záznam o běhu.

### 8.2 Plány spouštění

Plán se nastavuje v *Plánech spouštění* a jen tam; panel instance ukazuje její plány a odkazuje sem.
Jsou tu uvedena i opakování záměrů, ta se ale upravují v *Záměrech*.

1. *Plány spouštění* → *Nový plán*.
2. *Instance pluginu*: instance, kterou plán spouští (jen instance se spouštěčem *podle plánu*).
3. *Název*, v obou jazycích.
4. *Opakovat*: *Každých N minut*, *Každých N hodin*, *Denně*, *Týdně*, *Měsíčně*, s časem. Nejkratší
   je každých 5 minut; cokoli rychlejšího je událost a na události jsou hooky.
5. *Pokud předchozí běh ještě běží*: *Tento běh vynechat* (další to dožene; vhodné pro obnovy, jako
   je zrcadlo) nebo *Počkat a pak spustit* (nikdy žádný nevynechá; vhodné pro procházení).
6. *Další běhy* ukáže náhled časů. *Vytvořit plán*.

V řádku plánu se zobrazuje *Poslední běh*. *Spustit hned* spustí běh ručně a zobrazí ho jako
poslední běh; plán se nemění;
- *Pozastavit…* s důvodem (*Proč*), který se zobrazí u plánu, aby ho nikdo neobnovil příliš brzy;
  probíhající běh doběhne. *Obnovit* ho nechá zase běžet samo;
- *Upravit*, v editoru pak *Smazat plán…*; instanci lze dál spouštět ručně a její běhy zůstávají.

Časová osa nahoře ukazuje příštích 24 hodin, 7 dní nebo měsíc: jedna tečka je jeden běh.

![Plány spouštění s pozastaveným plánem zrcadla a jeho důvodem](images/schedules.png)
*Plány spouštění: časová osa a pozastavený plán s tím, kdo ho pozastavil a proč.*

---

## 9. Auditní stopa a pozorovatelnost

VERA nemá vlastní stránku auditu. Každá změna, kterou správce udělá (role, uživatelé, skupiny, správy,
instance pluginů, plány, hooky…), se zapíše do **auditní stopy**: kdo ji udělal, kdy a co se změnilo
pole po poli (tajný údaj pluginu jen jako *změněný*, nikdy jeho hodnota). Auditní stopa se uchovává
natrvalo.

Auditní stopu, záznamy aplikace, trasování a chyby z prohlížeče čtete v **HyperDX**, které nasazení
provozuje, je-li pozorovatelnost zapnutá. Zdroje v HyperDX:

| Zdroj | Co obsahuje |
|---|---|
| *Audit* | každá změna nastavení a každá událost z katalogu událostí; uchovává se natrvalo |
| *Access* | každý požadavek přes webový server: metoda, cesta (jen šablona, ne vyplněná adresa), stav, doba, velikost; nevzorkuje se |
| *Logs* | záznamy aplikace a workerů |
| *Traces* | trasování požadavků, úloh a volání pluginů; ve výchozím stavu se uchovává **10 %** (`observability.traceSampleRatio`), chyby, zobrazení stránek a úkony v prohlížeči vždy |
| *Client usage* | zobrazení stránek a zvolené úkony, pro přehled používání |
| *Metrics*, *Sessions* | metriky a relace prohlížeče | VERA dodává tři dashboardy pro auditní stopu (změny
přístupu, instance pluginů, projekty s jejich žádostmi), které se do HyperDX importují. Zprovoznění
HyperDX, jeho prvního uživatele a klíče pro příjem dat patří k nasazení: viz [INSTALLATION.md, kapitola 10](https://github.com/moravianlibrary/vera/blob/main/INSTALLATION.md#10-observability).

Co se vám hodí:
- když stránka ukáže *Něco se pokazilo*, *Zkopírovat podrobnosti* dá *Odkaz*; když ho vyhledáte v
  HyperDX, najdete chybu i požadavek, který k ní vedl;
- zdroj *Audit* odpoví na otázky „kdo změnil tuto roli“ nebo „kdo vypnul tuto instanci“;
- lidé se zaznamenávají jen pod ID uživatele, čtenáři vůbec; jména, e-maily, důvody ani texty zpráv
  se nezaznamenávají nikdy.

---

## 10. Řešení potíží

| Příznak | Pravděpodobná příčina | Co udělat |
|---|---|---|
| Člověk vidí *Zatím nemáte přístup* | nemá žádnou roli: výchozí role jeho přihlášení je žádná, nebo neodpovídalo mapování | *Správa uživatelů* → *Uživatelé*, vyberte ho, *Role…*; nebo nastavte výchozí roli v *Cestách dovnitř* |
| Člověk vidí *Stránku … nemůžete otevřít* | jeho role stránku nezahrnují | zkontrolujte jeho role; porovnejte s [tabulkou oprávnění](#co-davaji-dodavane-role) |
| Přihlášení odmítnuto: *Tento účet je pozastavený* | člověk je pozastavený | *Obnovit* v jeho záznamu |
| Přihlášení odmítnuto: *Přihlášení bylo zrušeno nebo odmítnuto u poskytovatele* | špatný klient, tajný klíč nebo adresa pro přesměrování u poskytovatele, nebo to člověk odmítl | zkontrolujte klienta u poskytovatele a adresu `<adresa VERA>/api/login/<id instance>/callback` |
| Člověk se přihlásí jako druhý, nový uživatel | první přihlášení přes jiného poskytovatele bez *Párovat podle e-mailu*, nebo se u poskytovatele změnil nárok s ID | *Propojit identitu…* u původního záznamu pro další přihlášení; zvažte *Párovat podle e-mailu* |
| Role od poskytovatele se neobjeví | mapování se uplatní jen při přihlášení; špatný název skupiny nebo *Claim skupin* | zkontrolujte *Nároky, které mapuje na role* a *Claim skupin*; ať se člověk přihlásí znovu |
| Roli nelze uložit | oprávnění chybí jiné, které potřebuje, nebo by nikdo nemohl spravovat přístup | řiďte se hláškou editoru: udělte potřebné oprávnění, nebo ponechte `access.manage` |
| Způsob přihlášení nelze vypnout | je to poslední zapnutý způsob | nejdřív zapněte jiný |
| Nechodí ověřovací e-mail ani e-mail k heslu | *Poštovní server* vypnutý nebo špatně nastavený; *Místní účty* uvádějí jiný *Poštovní kanál* | zkontrolujte a zapněte *Poštovní server*; v *Úlohách* hledejte neúspěšné běhy pošty |
| Místní účet vytvořený správcem se nemůže přihlásit | heslo ještě nenastavil, nebo mu odkaz po hodině vypršel | člověk použije *Zapomněli jste heslo?* (účet musí mít e-mail) |
| Hledání v katalogu nic nebo málo najde | zrcadlo není synchronizované: plán pozastavený, první běh ještě běží nebo selhal | *Plány spouštění*: obnovit; *Úlohy*: sledovat nebo *Spustit znovu*; panel instance ukazuje stav zrcadla; během prvního načítání vyhlaste *Systémové oznámení* |
| Hledání v katalogu nic nehledá | hledaný text má méně než 3 znaky | napište alespoň 3 znaky |
| Nechodí oznámení v prohlížeči | prohlížeč nebo systém je blokuje, nebo nasazení nemá klíče VAPID | *Předvolby → Uložené pohledy* → *Poslat zkušební oznámení*; hláška řekne, kde je chyba |
| Zrcadlo po změnách v katalogu nesedí | zastaralé kurzory | *Resetovat…* u katalogového adaptéru, pak *Spustit hned* |
| Kurátor nevidí návrh | žádné pravidlo správy ho nezařadilo do jeho správy, nebo jeho role nemá `request.read`/`request.decide` *ve správě* | zkontrolujte záznam správy a *Zařazuje do* u pravidla; podívejte se do záložní správy |
| Návrhy se hromadí v záložní správě a nikdo je nevidí | záložní správa nemá členy | přidejte jí členy |
| Pravidlo správy ukazuje v *Pluginech* varování | jeho správa byla smazána | upravte pravidlo a vyberte jinou správu |
| Nepřijaté přírůstky (*Nepodařilo se přijmout*) | příjem některých položek dávky selhal | *Digitalizace* → *Seskupit podle dávky* → *Zopakovat neúspěšné* |
| Dokument je zakázán omezením, které na něj nesedí | pravidlo špatně čte záznam | opravte katalog a *Znovu zkontrolovat*, nebo *Zrušit omezení…* |
| Doručení hooku *se vzdalo* | selhal kanál nebo cílová adresa | odstraňte příčinu, pak *Zopakovat* / *Zopakovat vše* v *Hookách* |
| Doručení hooků *čekají* | kanál je vypnutý, nebo se seskupují | zapněte kanál; *Odeslat hned* |
| Běh selhal | vnější systém nebyl dostupný, nebo je špatné nastavení | otevřete běh a přečtěte *Záznam*; opravte; *Spustit znovu* |
| *Spustit hned* je odmítnuto | instance je vypnutá, nebo neběží na požádání | zapněte ji; u registrů použijte plán |
| Instanci nelze zapnout | její verze je postavená pro jiný kontrakt | nahrajte verzi pro kontrakt 1.x |
| Nahrání pluginu odmítnuto | není to `.jar`, chybí popis, verze už je nainstalovaná, nebo nedůvěryhodný podepisovatel | zkontrolujte balíček; nového podepisovatele přidejte v nasazení |
| Zmizelo *Vygenerovat* nebo *Napsat…* | vypnul se poslední generátor seznamů nebo poslední instance zprávy | některou zapněte |
| Stránka ukáže *Něco se pokazilo* | chyba v klientu | *Zkopírovat podrobnosti*; *Odkaz* vyhledejte v HyperDX |

