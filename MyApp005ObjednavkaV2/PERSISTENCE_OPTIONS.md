# Možnosti trvalého ukládání objednávek

Aktuální aplikace předává objednávku mezi obrazovkami pomocí `Intent` extras. Tato data po ukončení aplikace nezůstanou uložená.

## Zvažované varianty

### 1. Room databáze – doporučená varianta

Room je vhodný pro strukturovaná data a historii více objednávek. Umožní objednávky přidávat, zobrazovat, filtrovat, upravovat a mazat. SQL dotazy kontroluje při kompilaci a nad SQLite poskytuje Kotlin API.

Objednávku by mohla reprezentovat entita s poli:

- `id: Long`
- `heroName: String`
- `hasArcana: Boolean`
- `hasImmortal: Boolean`
- `hasCourier: Boolean`
- `totalPrice: Int`
- `createdAt: Long`

Pro tento projekt je Room nejlepší volba, pokud má vzniknout historie objednávek nebo další obrazovka se seznamem objednávek.

### 2. DataStore

DataStore je vhodný pro malé množství dat, nastavení nebo jednu rozepsanou objednávku. Pro seznam objednávek, vyhledávání a částečné aktualizace se nehodí tak dobře jako Room.

### 3. Soubor JSON v interním úložišti

Jednoduchá varianta bez databáze. Aplikace by celý seznam objednávek serializovala do jednoho souboru. Je použitelná pro malé školní demo, ale aplikace musí sama řešit formát, souběh zápisů, chyby souboru a aktualizaci jednotlivých záznamů.

### 4. Cloudová databáze nebo vlastní server

Je potřebná, pokud mají být objednávky dostupné na více zařízeních nebo je má zpracovávat prodejce. Vyžaduje připojení k internetu, autentizaci, zabezpečení a serverovou část. Pro aktuální rozsah zadání je zbytečně složitá.

## Doporučený další krok

Přidat Room, vytvořit `OrderEntity`, `OrderDao` a databázi. Po stisknutí tlačítka Objednat uložit záznam mimo hlavní vlákno a následně otevřít rekapitulaci. Volitelně lze přidat třetí obrazovku s historií objednávek.

## Zdroje

- [Přehled ukládání dat v Androidu](https://developer.android.com/training/data-storage)
- [Lokální databáze Room](https://developer.android.com/training/data-storage/room)
- [Jetpack DataStore](https://developer.android.com/topic/libraries/architecture/datastore)
- [Soubory v interním úložišti aplikace](https://developer.android.com/training/data-storage/app-specific)
