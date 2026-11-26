# DEC-0025: A text in several languages falls back to English, and plugins write theirs

> **Decided** on 2026-11-26. Replaces the fallback of
> [DEC-0021](DEC-0021-names-in-each-language.md) (*the other one*); the rest of DEC-0021 stands.

**Context.** DEC-0021 holds a name in each language the interface speaks and shows it in the
viewer's language, *or in the other one*. That holds only while there are two languages. The
texts plugins supply (defects, rule labels, the reason a restriction, a classifier or a list
generator gives, what a photo reading says, the labels and help of configuration fields) are in
the one language their author wrote, so a Czech reader sees English
([L97](../ledger.md#l97-plugin-texts-are-in-one-language)).

**Decision.**
- **A text held in several languages is a map of language to text**, with any number of
  languages (`{ "cs": "…", "en": "…" }`), not a pair.
- **It is shown in the viewer's language, else in English, else in the first language it has.**
  The last step is for a name an administrator gave in one language only.
- **Plugins write their texts in each language they offer, English always among them.** Fixed
  texts sit in the descriptor (rule labels, configuration field labels and help); texts an
  answer carries (a defect's public and internal text, a reason) are such maps too. A package
  whose descriptor lacks English for a text is refused on upload; an answer without English is
  refused as the plugin's failure. A plugin API minor version; the shipped plugins write Czech
  and English.
- **Names an administrator gives** keep DEC-0021's *at least one language*, and take this
  fallback.

**Rejected.**
- *Plugins answer codes that VERA words* (as refusals,
  [DEC-0020](DEC-0020-refusals-are-worded-by-code.md)): every rule of every plugin would need its
  text in VERA first, so another library's new rule would wait for a VERA release, and a detail
  (*16 ff., 18 images delivered*) would need templates.
- *Czech as the fallback*: plugins from other libraries are written in English first; English is
  the language every author can be asked for.
- *The other language*: there may be more than two.
