package fi.tetris.peli;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Every text in Finnish and English. Finnish unless English was chosen in settings. */
final class Texts {
    private static final String[][] ALL = {
            {"title", "Tetris", "Tetris"},
            {"MARATHON", "Klassinen", "Classic"},
            {"SPRINT", "40 riviä", "40 lines"},
            {"ULTRA", "2 minuuttia", "2 minutes"},
            {"MARATHONAbout", "Vauhti kiihtyy 10 rivin välein", "Speeds up every 10 lines"},
            {"SPRINTAbout", "Tyhjennä 40 riviä mahdollisimman nopeasti", "Clear 40 lines as fast as you can"},
            {"ULTRAAbout", "Kerää pisteitä kahdessa minuutissa", "Score as much as you can in two minutes"},
            {"record", "Ennätys", "Best"},
            {"levelN", "Taso #", "Level #"},
            {"play", "Pelaa", "Play"},
            {"resume", "Jatka", "Continue"},
            {"stats", "Tilastot", "Statistics"},
            {"settings", "Asetukset", "Settings"},
            {"home", "Koti", "Home"},
            {"new", "Uusi peli", "New game"},
            {"rules", "Ohjeet", "How to play"},
            {"close", "Sulje", "Close"},
            {"cancel", "Peruuta", "Cancel"},
            {"pause", "Tauko", "Pause"},
            {"left", "Vasen", "Left"},
            {"right", "Oikea", "Right"},
            {"rotate", "Käännä", "Rotate"},
            {"down", "Alas", "Down"},
            {"drop", "Pudota", "Drop"},
            {"hold", "Talteen", "Hold"},
            {"held", "Tallessa", "Hold"},
            {"next", "Seuraavat", "Next"},
            {"score", "Pisteet", "Score"},
            {"lines", "Rivit", "Lines"},
            {"level", "Taso", "Level"},
            {"time", "Aika", "Time"},
            {"newAsk", "Aloitetaanko uusi peli?", "Start a new game?"},
            {"newWarn", "Kesken jäänyt peli päättyy.", "The unfinished game ends."},
            {"startNew", "Aloita uusi", "Start new"},
            {"over", "Peli päättyi", "Game over"},
            {"finished", "Valmis!", "Finished!"},
            {"timeUp", "Aika loppui", "Time is up"},
            {"newRecord", "Uusi ennätys!", "New record!"},
            {"theme", "Teema", "Theme"},
            {"green", "Vihreä", "Green"},
            {"blue", "Sininen", "Blue"},
            {"wine", "Punainen", "Red"},
            {"night", "Tumma", "Dark"},
            {"light", "Vaalea", "Light"},
            {"language", "Kieli", "Language"},
            {"buttons", "Painikkeet", "Buttons"},
            {"vibration", "Värinä", "Vibration"},
            {"on", "Päällä", "On"},
            {"off", "Pois", "Off"},
            {"version", "Versio", "Version"},
            {"checkUpdates", "Tarkista päivitykset", "Check for updates"},
            {"update", "Päivitys", "Update"},
            {"updateDo", "Päivitä", "Update"},
            {"retry", "Yritä uudelleen", "Try again"},
            {"checking", "Tarkistetaan…", "Checking…"},
            {"loading", "Ladataan päivitystä…", "Downloading the update…"},
            {"upToDate", "Sinulla on uusin versio (#).", "You have the newest version (#)."},
            {"newVersion", "Uusi versio # on saatavilla.", "Version # is available."},
            {"updateHow", "Peli sulkeutuu asennuksen ajaksi. Avaa se sitten uudelleen, niin voit jatkaa samasta kohdasta.",
                    "The game closes while it installs. Open it again afterwards to continue where you left off."},
            {"confirmInstall", "Hyväksy asennus puhelimen omassa ikkunassa. Jos puhelin kysyy lupaa asentaa sovelluksia Tetriksestä, salli se.",
                    "Accept the installation in the phone's own window. If the phone asks whether Tetris may install apps, allow it."},
            {"checkFailed", "Päivityksiä ei voitu tarkistaa. Katso, että puhelin on verkossa.",
                    "Could not check for updates. See that the phone is online."},
            {"updateFailed", "Päivitys ei onnistunut. Peli toimii entiseen tapaan.",
                    "The update did not succeed. The game works as before."},
            {"resetStats", "Nollaa tilastot", "Reset statistics"},
            {"resetAsk", "Nollataanko kaikki tilastot?", "Reset all statistics?"},
            {"resetWarn", "Tätä ei voi kumota.", "This cannot be undone."},
            {"reset", "Nollaa", "Reset"},
            {"played", "Pelatut", "Played"},
            {"bestScore", "Parhaat pisteet", "Best score"},
            {"bestTime", "Paras aika", "Best time"},
            {"mostLines", "Eniten rivejä", "Most lines"},
            {"highestLevel", "Korkein taso", "Highest level"},
            {"rule1", "Täytä vaakarivi palikoilla, niin se katoaa. Peli päättyy, kun uusi palikka ei enää mahdu pelialueelle.",
                    "Fill a row with blocks and it disappears. The game ends when a new piece no longer fits."},
            {"rule2", "Neljä riviä kerralla antaa eniten pisteitä. Myös peräkkäiset tyhjennykset ja pudottaminen tuovat lisää.",
                    "Four rows at once score the most. Clearing rows in succession and dropping pieces also add points."},
            {"rule3", "Voit panna yhden palikan talteen ja ottaa sen käyttöön myöhemmin.",
                    "You can put one piece on hold and use it later."},
            {"gestures", "Voit ohjata myös sormella pelialueella:", "You can also play with a finger on the board:"},
            {"gesture1", "Pyyhkäisy ylös tai napautus kääntää palikan.", "Swipe up or tap to rotate."},
            {"gesture2", "Pyyhkäisy oikealle tai vasemmalle siirtää sitä.", "Swipe right or left to move."},
            {"gesture3", "Pyyhkäisy alas pudottaa sen. Hitaasti raahaamalla se laskeutuu rivi kerrallaan.", "Swipe down to drop. Drag slowly to lower it row by row."},
            {"gesture4", "Tallessa-ruudun napautus panee sen talteen.", "Tap the Hold box to hold."},
    };

    private final Map<String, String> texts = new HashMap<>();
    final boolean english;

    Texts(String language) {
        english = "en".equals(language);
        for (String[] t : ALL) {
            texts.put(t[0], t[english ? 2 : 1]);
        }
    }

    String get(String key) {
        String t = texts.get(key);
        if (t == null) {
            throw new IllegalArgumentException(key);
        }
        return t;
    }

    String get(String key, Object value) {
        return get(key).replace("#", String.valueOf(value));
    }

    /** 12345 as 12 345 in Finnish and 12,345 in English. */
    String number(long n) {
        return String.format(Locale.ENGLISH, "%,d", n).replace(",", english ? "," : "\u00a0");
    }

    static String clock(long ms) {
        long s = ms / 1000;
        return s / 60 + String.format(Locale.ROOT, ":%02d", s % 60);
    }

    /** With tenths of a second, for results. */
    String exact(long ms) {
        return clock(ms) + (english ? "." : ",") + ms / 100 % 10;
    }
}
