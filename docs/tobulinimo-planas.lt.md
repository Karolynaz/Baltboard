# „Baltboard“ tobulinimo planas

Peržiūros pagrindas – 2.0.60, Git versija `6f3913c`. Apimtis – klaviatūros langas, spartieji nustatymai, teksto keitimas, iškarpinė, žodynas ir atsarginės kopijos. Automatines patikras papildo toliau aprašyti bandymai telefone.

## Įgyvendinta šioje pataisoje

- **Matinis stiklas.** `AnySoftKeyboardBase.updateSoftInputWindowLayoutParameters` išplečia įvesties langą per ekraną. Ankstesnis `FLAG_BLUR_BEHIND` veikė už viso lango, o tankus atspalvis slėpė efektą. Dabar `KeyboardBackdrop` prašo sistemos sulieti tik klaviatūros dydžio sluoksnį. Klavišai ir užrašai piešiami virš jo. Kai sistema suliejimą išjungia, naudojamas vientisas temos fonas. Išsaugotas ankstesnis nustatymo raktas.
- **Spartieji nustatymai.** Ilgai paspaudus krumpliaratį, `QuickSettingsView` rodo tris eilutes. Etiketei skirta kairė pusė, jungikliui – dešinė. Visa eilutė aktyvi. Įjungus kitą ranką, ankstesnis pasirinkimas išsijungia. Išjungus pasirinktą ranką grąžinamas įprastas plotis. Padalijimo parinktis skirta plačiam horizontaliam langui.

### Patikra telefone prieš leidimą

1. „Android 12“ ar naujesniame telefone atverti programą su kontrastingu, po klaviatūra besitęsiančiu fonu. Palyginti įjungtą ir išjungtą efektą. Po klavišais turi likti spalvų dėmės be smulkių detalių. Virš klaviatūros tekstas turi likti ryškus. Kai programa savo turinį sutalpina virš klaviatūros, po ja gali būti tik vienspalvis fonas.
2. Patikrinti šviesią ir tamsią temas, ekrano pasukimą, viso ekrano redagavimą, iškarpinę, AI skydelį ir klaviatūros uždarymą. Suliejimo sritis turi sekti klaviatūros ribas ir užsidarius išnykti. Patikrinti sisteminį suliejimo išjungimą ir senesnį įrenginį.
3. Patikrinti siaurą ekraną, 200 % šriftą ir „TalkBack“. Visi trys pavadinimai turi būti perskaitomi, būsenos paskelbiamos, paskutinė eilutė pasiekiama slenkant. Pakeisti ranką dukart, išjungti, perjungti padalijimą, užverti ir vėl atverti meniu. Patikrinti būsenas po proceso paleidimo iš naujo.

## Įgyvendinti plano darbai

### P0. Teksto apsauga

1. **AI pakeitimas.** `SoftKeyboard` susieja kopiją su įvesties sesija ir absoliučia teksto pradžia. Prieš įterpiant tikrinamas aktyvus pažymėjimas arba tekstas abipus žymeklio. Visas intervalas pažymimas ir pakeičiamas vienu `commitText` kvietimu. Jei redaktorius neleidžia patvirtinti ribų, lieka peržiūra su kopijavimo veiksmu. Patikra telefone – pažymėti antrą iš dviejų vienodų žodžių, pakeisti pažymėjimą laukimo metu ir įsitikinti, kad pirmas žodis neperrašomas. Pakartoti su jaustukais ir keliomis pastraipomis.
2. **Iškarpinės šablonai.** `BaltboardClipboardStore` senoms JSON eilutėms ir objektams priskiria pastovius ID. Išsaugant ar trinant tikrinamas ID, tekstas ir prisegimo būsena. Dingus originalui galima įrašyti naują šabloną. Klaviatūra sujungia savo pakeitimus su naujesniais nustatymų ir importo įrašais. Patikra – pradėti redaguoti B, nukopijuoti A, tada išsaugoti B. Pakartoti trinant ir po importo. A turi likti.

### P1. Atkūrimas ir sparta

3. **Prisegtų įrašų importas.** Prisegimui ir dublikatų aptikimui taikomas tas pats NFC bei eilučių pabaigų normalizavimas. Saugomas jau esančio įrašo originalus tekstas. Testas dukart importuoja sudėtines lietuviškas raides bei CRLF ir LF variantus.
4. **Žodyno paieška.** `DictionaryScreen` pakartotinai naudoja `ListView` eilutes. Paieškos raktai paruošiami įkeliant žodžius. Filtravimas vykdomas fone, o pasenę rezultatai atmetami pagal užklausos numerį ir aktyvų ekraną.
5. **Žodyno įrašymas.** Vietinė SQLite saugykla naudoja transakciją ir automatinius ID. Sistemos žodyne pervadinimas vyksta vienu atnaujinimu. Abi saugyklos atskiria kalbas, pervadinant išsaugo dažnį ir atmeta konfliktą su kitu žodžiu. Tiesiogiai pridedant jau esamą tos kalbos žodį atnaujinamas dažnis. Laikina skaitymo klaida nebetrina vietinės duomenų bazės.

### Filtravimo matavimas

Debesijos JDK 21, 60 apšilimo ir 100 matuotų užklausų kiekvienam dydžiui. Žodžiai sudaryti iš „Ąžuolas“ ir eilės numerio, užklausos iš „azuolas“ ir vieno skaitmens. Kiekvienai užklausai palyginta rezultatų sudėtis bei eilės tvarka. Lentelėje pateiktas vieno bandymo 95-asis procentilis.

| Žodžių | Normalizavimas kaskart | Iš anksto paruošti raktai |
|---:|---:|---:|
| 100 | 0,091 ms | 0,029 ms |
| 1 000 | 1,091 ms | 0,068 ms |
| 10 000 | 15,491 ms | 0,173 ms |

Matavimas apima tik filtravimą. Telefone dar reikia matuoti trukmę nuo paspaudimo iki rezultatų parodymo ir praleistus kadrus. Tikslas – 95 procentai užklausų per 100 ms su 10 000 žodžių. Greitai rašant ir trinant turi likti naujausios užklausos rezultatai.

### P2. Privatumas ir leidimo patikros

6. **Atsarginės kopijos.** AI ir įrankių juostos 1 versijos duomenims apibrėžti konkretūs leidžiami raktai ir jų tipai. Atkūrimas keičia tik atpažintus laukus. Nežinomi laukai ir netinkami tipai praleidžiami. Testuose tikrinamas eksportuotas XML ir importo poveikis vietiniams duomenims.
7. **Ekranai ir patikros.** Žodynas ir šablonai perkelti į `DictionaryScreen` bei `SnippetsScreen`. Jų tekstai pateikti LT ir EN ištekliuose. Paleidus `scripts/check-baltboard.sh` surenkamas „Personal“ APK, tikrinami klaviatūros, iškarpinės, žodyno ir atsarginių kopijų testai. Numatytoji komanda yra projekto `gradlew`. Paruoštoje debesijos aplinkoje po aktyvavimo galima vykdyti `GRADLE_BIN=gradle scripts/check-baltboard.sh`. Prieš leidimą atlikti ir šiame dokumente nurodytas telefono patikras.
