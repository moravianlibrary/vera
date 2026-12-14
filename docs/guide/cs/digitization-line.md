# VERA v digitalizační lince

Tento dokument popisuje, jakou roli hraje VERA 1.0.0 v digitalizační lince knihovny a jak se k ní
linka připojí. Je určen těm, kdo linku navrhují a provozují, i těm, kdo VERA posuzují jako výsledek
výzkumu a vývoje. Podrobnosti obsluhy jsou v [uživatelské příručce](user-guide.md) a v [příručce správce](admin-guide.md).

## Co VERA v lince dělá

VERA je **plánovací a evidenční vrstva** před skenováním a po něm. Rozhoduje, **co** se bude
digitalizovat a **kdy**, a vede o každém dokumentu záznam až do jeho zveřejnění.

```
 Katalogy (Aleph, SKC) Registry (Kramerius, RDCZ)
       │                       │
       ▼                       ▼
 ┌──────────────────────────────────────────────┐
 │ VERA                                         │
 │  návrhy → rozhodnutí → kontroly záznamu      │
 │  → kategorie a záměry → digitalizační seznam │
 └──────────────────────────────────────────────┘
       │ seznam (export, hook)          ▲ hotovo, odkaz
       ▼                                │
 ┌──────────────────────────────────────────────┐
 │ Digitalizační linka                          │
 │  vyzvednutí z fondu → skenování → zpracování │
 │  → ukládání a zpřístupnění (Kramerius)       │
 └──────────────────────────────────────────────┘
```

| VERA dělá | VERA nedělá |
|---|---|
| přijímá návrhy čtenářů, zaměstnanců a projektů | neskenuje a neřídí skenery |
| ověřuje katalogizační záznam (Aleph, SKC) a existující digitalizáty (Kramerius, RDCZ) | neopravuje katalog: vadu hlásí a odkáže do katalogu |
| hlídá pravidla, která digitalizaci zakazují | nevytváří obrazová data, OCR ani balíčky pro dlouhodobé uložení |
| plánuje práci podle kategorií, záměrů, projektů a cílů ve stranách | neukládá skeny |
| sestavuje **digitalizační seznamy** pro skenovací pracoviště | |
| eviduje průběh a zveřejnění a dává vědět žadatelům | |

VERA tak nezávisí na tom, jak linka skenuje a kam ukládá. Linka může být NDK, vlastní linka knihovny
nebo externí dodavatel; z pohledu VERA jde vždy o to, **kdo dostane seznam** a **jak se vrátí
výsledek**.

## Co linka od VERA dostane

Jednotkou práce je **digitalizační seznam**: číslo (například `L-2026-014`), název, termíny
zahájení a konce a dokumenty. Každý dokument nese ID záznamu v katalogu, svazek nebo číslo, název,
typ, signaturu, identifikátory (ČNB, ISBN, ISSN), počet stran, vlastnosti (například velikost nebo
stav vazby), kategorii, prioritu a projekt.

Seznam se do linky dostane jednou z těchto cest:

| Cesta | Jak | Kdy se hodí |
|---|---|---|
| **Ruční export** | digitalizační kurátor u seznamu zvolí *Exportovat…* a soubor předá | malý provoz, přechodné období |
| **Hook s přílohou** | při události seznamu (`list.started`, `list.created`) pošle VERA zprávu s přiloženým exportem | pravidelný provoz bez zásahu člověka |
| **Hook s daty** | VERA pošle dokument JSON se seznamem a všemi jeho dokumenty | linka, která data zpracuje strojově |

**Exportní profily** určují, co soubor obsahuje. Dodávané jsou *Pro skenování* (CSV: signatura, čárový kód, název,
svazek, strany, řazeno podle signatury, aby se dokumenty daly vyzvednout z fondu po
řadě) a *Přehled* (XLSX). Další profil si správce nastaví v aplikaci: sloupce vybírá ze seznamu
polí, bez programování.

**Hooky** posílají zprávu na pevné místo, když se něco stane. Pro linku jsou podstatné:

| Událost | Kdy nastane |
|---|---|
| `list.created` | seznam vznikl |
| `list.started` | seznam začal (k datu zahájení nebo tlačítkem *Zahájit hned…*); skenovací pracoviště má začít |
| `list.dates_moved` | změnily se termíny |
| `iteration.listed` | dokument přibyl do seznamu |
| `iteration.not_digitizable` | dokument nebylo možné digitalizovat |
| `list.marked_done`, `iteration.digitized` | seznam je hotový, jeho dokumenty digitalizované |
| `iteration.published` | dokument má odkaz a je zveřejněn |
| `list.deleted` | seznam byl zrušen |

Každá zpráva nese dokument JSON se schématem `vera.hook/1`: událost, kdo nebo co ji způsobilo, co
se změnilo a u událostí seznamu **celý seznam se všemi dokumenty**, takže příjemce nemusí do VERA
volat zpět. Události mají stálé ID, takže je příjemce při opakovaném doručení pozná. Pole se v rámci
verze schématu jen přidávají, nikdy se nemění ani neodebírají. Popis je v repozitáři,
[popis hooků v repozitáři](https://github.com/moravianlibrary/vera/blob/main/docs/reference/integrations/hooks.md).

**Doručovací kanály** určují, jak zpráva odejde. Verze 1.0.0 dodává e-mail (*SmtpMailer*), který
umí přiložit export. Kanál je plugin, takže **webhook (HTTPS), SFTP, sdílená složka nebo chat** se
doplní jako samostatný plugin podle rozhraní pluginů, bez změny VERA. VERA u každého doručení
eviduje pokusy, opakuje neúspěšná doručení podle nastavení hooku a ukazuje, co se nepodařilo.

## Co se z linky vrací do VERA

| Krok | Dnes (1.0.0) | Doplnitelné pluginem |
|---|---|---|
| dokument nebylo možné naskenovat | kurátor u položky zvolí *Nebylo možné digitalizovat…* s důvodem pro žadatele | |
| seznam je naskenován | kurátor zvolí *Označit jako hotový…*; dokumenty jsou *Digitalizováno* | |
| dokument je zveřejněn | kurátor zadá odkaz (*Přidat odkaz…*, adresa nebo PID); žadatelé vidí *Dostupné* | dodávaný *KrameriusPublicationDetector* může hledat odkaz v Krameriovi podle plánu |
| digitalizát už existuje jinde | instance registru Kramerius nebo RDCZ ho najde při návrhu, příjmu a opakované kontrole | další registry |

Zveřejnění může potvrdit kurátor ručně nebo ho podle plánu vyhledat dodávaná implementace
*KrameriusPublicationDetector*. Její instance potřebuje adresu API a prohlížeče konkrétního
Krameria.

## Co nová linka potřebuje

1. **Dohodnout, co linka potřebuje vědět**, a podle toho nastavit exportní profil (sloupce a
   řazení). Bez programování.
2. **Zvolit cestu předání**: e-mail s přílohou funguje hned (hook na `list.started` s exportním
   profilem); pro strojové předání napsat **doručovací kanál** (webhook nebo SFTP). Jde o malý
   plugin nad stabilním rozhraním (kontrakt pluginů 1.0, podepsaný balíček `.jar`).
3. **Uzavřít zpětnou vazbu**: dokud linka nehlásí stav sama, kurátor označí seznam jako hotový a
   přidá odkazy; s **detektorem zveřejnění** se odkazy doplní samy.
4. **Plánovat podle kapacity linky**: délku a velikost seznamů (počet stran, termíny) určuje
   digitalizační kurátor; záměry a rozložení kategorií hlídají, aby linka zpracovávala to, co si
   knihovna předsevzala.

## Technické shrnutí

- VERA je webová aplikace (Java 25, Spring Boot, PostgreSQL 18; klient React) nasazovaná přes Helm,
  Docker Compose nebo přímo na server; zdrojový kód je otevřený (GPL-3.0) na
  <https://github.com/moravianlibrary/vera>.
- Vše, co VERA potřebuje od okolí, je **plugin** s verzovaným a podepsaným rozhraním: katalog,
  registry, kontroly záznamu, přihlašování, doručovací kanály, exporty. Nová linka, jiný katalog nebo
  jiný repozitář se připojí pluginem, ne úpravou aplikace.
- Každá změna i každá událost se zapisuje do auditní stopy; provoz je sledovatelný (OpenTelemetry,
  ClickHouse, HyperDX).

Software VERA vznikl na základě institucionální podpory dlouhodobého koncepčního rozvoje výzkumné
organizace poskytované Ministerstvem kultury.
