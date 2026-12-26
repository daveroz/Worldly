package app.currencyexchange.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Locale;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The app's two languages (3.8): everything it says has its Spanish, with the same blanks to fill. */
public class SayTest {
    private static final String WORDS = "\"(?:[^\"\\\\\\n]|\\\\.)*\"";

    @After
    public void english() { Locale.setDefault(Locale.US); }

    @Test
    public void everythingSaidHasItsSpanish() throws Exception {
        Locale.setDefault(new Locale("es", "CO"));
        Pattern said = Pattern.compile("Say\\.s\\((" + WORDS + "(?:\\s*\\+\\s*" + WORDS + ")*)");
        int found = 0;
        for (File f : new File("src/main/java/app/currencyexchange/widget").listFiles()) {
            String code = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            for (Matcher m = said.matcher(code); m.find(); ) {
                StringBuilder en = new StringBuilder();
                for (Matcher w = Pattern.compile(WORDS).matcher(m.group(1)); w.find(); )
                    en.append(w.group(), 1, w.group().length() - 1);
                String key = en.toString().replace("\\u00B7", "\u00B7").replace("\\u201c", "\u201C").replace("\\u201d", "\u201D");
                if (f.getName().equals("Say.java")) continue;
                found++;
                String es = Say.s(key);
                assertTrue(f.getName() + ": no Spanish for \"" + key + "\"", Say.knows(key));
                assertEquals(key, key.replaceAll("[^%]|%(?![sd])", "").length(), es.replaceAll("[^%]|%(?![sd])", "").length());
            }
        }
        assertTrue("found " + found, found > 90);
    }

    @Test
    public void saysTheMonthInSpanish() {
        TreeMap<LocalDate, Double> days = new TreeMap<>();
        LocalDate today = LocalDate.of(2026, 12, 26);
        days.put(today.minusDays(30), 4468d);
        Trend.Month m = Trend.month(days, 4410, today);
        Locale.setDefault(new Locale("es", "CO"));
        assertEquals("1.3% menos que hace 30 d\u00EDas", m.words());
        assertEquals("S\u00E1bado", Say.date(today, "EEEE"));
        assertEquals("26 dic", Say.date(today, "d MMM"));
        Locale.setDefault(Locale.US);
        assertEquals("1.3% lower than 30 days ago", m.words());
        assertEquals("Saturday", Say.date(today, "EEEE"));
    }

    @Test
    public void citiesAndNotes() {
        Locale.setDefault(new Locale("es", "CO"));
        assertEquals("Ciudad de M\u00E9xico", Say.city("Mexico City"));
        assertEquals("Charlotte", Say.city("Charlotte"));
        assertEquals("KWD: tasa diaria (Wise no la cotiza)", Say.note("KWD: daily rate (Wise doesn't quote it)"));
        assertEquals("exacta", Say.note("exact"));
        assertEquals("aproximada", Say.note("inexact"));
        assertEquals("bogota", Say.plain("Bogot\u00E1"));
        Locale.setDefault(Locale.US);
        assertEquals("Mexico City", Say.city("Mexico City"));
    }
}
