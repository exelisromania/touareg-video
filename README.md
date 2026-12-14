# Touareg Video

Aplicație Android personală care arată YouTube pe ecranul Android Auto (testată pentru Samsung S23 Ultra + VW Touareg), **doar cu mașina oprită**.

## Cum funcționează

- Se declară în Android Auto ca aplicație de **navigație**. E singura categorie care primește acces la suprafața ecranului mașinii.
- Pe suprafața aceea pune un `VirtualDisplay` cu un `WebView` care încarcă YouTube (`m.youtube.com`, sau `youtube.com/tv` în modul TV).
- Atingerile și glisările de pe ecranul mașinii sunt trimise în pagină.
- `ParkingGuard` citește viteza de la mașină (permisiunea `CAR_SPEED` din Android Auto) sau, dacă mașina nu o trimite, din GPS-ul telefonului. Peste 2 km/h (5 km/h pe GPS), sau dacă nu se știe viteza, imaginea e acoperită cu negru și se aude doar sunetul.

## Butoane în mașină

| Buton | Ce face |
|---|---|
| ← | Înapoi (iese din ecran complet, pagina anterioară, sau „Back” în YouTube TV) |
| 🔍 / ✓ | Căutare cu tastatura mașinii (mod mobil) / OK (mod TV) |
| 📺 / 📱 | Schimbă între YouTube mobil și YouTube TV |
| ⌂ | Pagina principală YouTube |
| ✥ / ↻ (dreapta) | Mod glisare / reîncarcă |

## Compilare

Automat: fiecare push pe GitHub rulează `.github/workflows/build.yml` și produce APK-ul ca artefact („TouaregVideo-apk”) în tab-ul Actions.

Local (Android Studio sau JDK 17 + Android SDK):

```sh
./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

## Instalare pe telefon

1. Copiază APK-ul pe telefon și deschide-l (permite „Instalare aplicații necunoscute” pentru Fișierele mele / browser când ți se cere).
2. Deschide **Touareg Video** pe telefon → „Dă acces la locație și viteză”.
3. Android Auto → atinge de 10 ori „Versiune” → ⋮ → Setări dezvoltator → bifează **Surse necunoscute**.
4. Android Auto → **Personalizează lansatorul** → bifează Touareg Video.
5. Conectează telefonul la mașină și deschide Touareg Video din lista de aplicații.

## Siguranță

Video-ul e blocat cât timp mașina merge. Nu ocoli această protecție: e acolo pentru tine și pentru ceilalți. Aplicația nu poate fi publicată pe Play Store (Google nu permite video în Android Auto pe telefon), e doar pentru uz personal.

## Test acasă, fără mașină (Desktop Head Unit)

1. Android Studio → SDK Manager → SDK Tools: bifează **Android Auto Desktop Head Unit Emulator** și **Android SDK Platform-Tools**.
2. Pe telefon: Opțiuni dezvoltator → Depanare USB. În Android Auto: 10 atingeri pe „Versiune” → ⋮ → **Start head unit server**.
3. Pe PC, cu telefonul pe USB, din folderul SDK (`%LOCALAPPDATA%\Android\Sdk`):
   ```
   platform-tools\adb forward tcp:5277 tcp:5277
   extras\google\auto\desktop-head-unit.exe
   ```
4. Acasă nu există viteza mașinii: în Touareg Video pe telefon apasă **Mod test acasă, 15 minute**. După 15 minute protecția revine singură.
