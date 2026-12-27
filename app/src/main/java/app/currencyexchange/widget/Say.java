package app.currencyexchange.widget;

import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The app's words in its two languages (3.8). The code is written in English and says {@code Say.s("Refresh")}; this holds
 * the Spanish, shown when the phone's settings say Spanish: for the phone, or for Worldly alone (Android 13: Settings,
 * Apps, Worldly, Language). The widgets follow it too. A word with no Spanish here stays English ({@code SayTest} finds
 * those).
 */
final class Say {
    private Say() {}

    /** The phone's language, or the one its settings give Worldly. */
    static boolean spanish() { return "es".equals(Locale.getDefault().getLanguage()); }

    /** The language of days and months. */
    static Locale dates() { return Locale.getDefault(); }

    /** The language of countries' and currencies' names. */
    static Locale names() { return spanish() ? dates() : Locale.ENGLISH; }

    /** {@code en} in the app's language, with {@code with} in its %s and %d. */
    static String s(String en, Object... with) {
        String t = spanish() ? ES.getOrDefault(en, en) : en;
        return with.length == 0 ? t : String.format(Locale.US, t, with);
    }

    /** Whether {@code en} has its Spanish ("Widgets" is the same word in both). */
    static boolean knows(String en) { return ES.containsKey(en); }

    /** A clock city as shown; it is kept and looked up by its English name. */
    static String city(String en) {
        String t = spanish() ? CITIES.get(en) : null;
        return t == null ? Util.capWords(en) : t;
    }

    /** {@code when} as {@code pattern}; Spanish days and months begin with a capital, being on their own, and have no full stops. */
    static String date(TemporalAccessor when, String pattern) {
        String t = DateTimeFormatter.ofPattern(pattern, dates()).format(when);
        return spanish() ? cap(t.replace(".", "")) : t;
    }

    /** With its first letter a capital (Spanish names of currencies come without). */
    static String cap(String t) { return t.isEmpty() ? t : t.substring(0, 1).toUpperCase(dates()) + t.substring(1); }

    /** What's searched for or in, without capitals or accents: "bogota" finds Bogot\u00E1. */
    static String plain(String t) {
        return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** A note the updates kept (always kept in English): its known words in the app's language. */
    static String note(String kept) {
        if (!spanish()) return kept;
        for (int i = 0; i < NOTES.length; i += 2) kept = kept.replace(NOTES[i], NOTES[i + 1]);
        return kept;
    }

    private static final String[] NOTES = {
            "Wise doesn't quote it", "Wise no la cotiza",
            "(showing estimate: market rate + fee)", "(se muestra un estimado: tasa de mercado + comisi\u00F3n)",
            "inexact (exact alarms not allowed)", "aproximada (alarmas exactas no permitidas)",
            "inexact", "aproximada", "exact", "exacta",
            "daily rate", "tasa diaria", "daily:", "diaria:", "no rate for", "sin tasa para", "no rate", "sin tasa",
            "empty value for", "valor vac\u00EDo para", "no response", "sin respuesta",
            "city not found", "ciudad no encontrada", "not found", "no encontrada",
            "alarm", "alarma", "restart", "reinicio", "shown", "a la vista", "service", "servicio", "tick", "minuto"};

    private static final Map<String, String> ES = new HashMap<>(), CITIES = new HashMap<>();

    private static void es(String en, String es) { ES.put(en, es); }

    static {
        es("Clocks", "Relojes");
        es("Rates", "Tasas");
        es("Widgets", "Widgets");
        es("Status", "Estado");
        es("Refresh", "Actualizar");
        es("Updating…", "Actualizando…");
        es("Updating rates…", "Actualizando tasas…");
        es("Refreshing…", "Actualizando…");
        es("The cities on your World clocks widget", "Las ciudades de tu widget de relojes");
        es("Clocks on the widget", "Relojes en el widget");
        es("Your cities", "Tus ciudades");
        es("Tap a city to choose another. Every place in the list has its own 3D scene.",
                "Toca una ciudad para elegir otra. Cada lugar de la lista tiene su propia escena en 3D.");
        es("Up to four clocks sit in one row; six or eight in two even rows, so every clock keeps its shape.",
                "Hasta cuatro relojes van en una fila; seis u ocho, en dos filas iguales, para que cada reloj conserve su forma.");
        es("Sky motion", "Movimiento del cielo");
        es("Animated", "Animado");
        es("Still", "Fijo");
        es("Animated: the stars twinkle, the clouds drift, the trees sway with the wind and now and then a plane crosses far away, while the screen is on. It needs the same small notification as the Sound widget and uses a little more battery; with Screen use allowed (Access) it uses none while another app is in front. Still: one picture a minute.",
                "Animado: las estrellas titilan, las nubes pasan, los árboles se mecen con el viento y de vez en cuando cruza un avión a lo lejos, mientras la pantalla está encendida. Necesita la misma notificación pequeña que el widget de Sonido y gasta un poco más de batería; con Uso de pantalla permitido (Accesos) no gasta nada mientras hay otra app al frente. Fijo: una imagen por minuto.");
        es("Market and Visa, side by side", "Mercado y Visa, lado a lado");
        es("Your currencies", "Tus monedas");
        es("Rows on the widget", "Filas en el widget");
        es("in %s", "en %s");
        es("Change %s", "Cambiar %s");
        es("Convert to", "Convertir a");
        es("Visa fee", "Comisión de Visa");
        es("Your bank's fee", "Comisión de tu banco");
        es("Added to Visa's rate, as on your statement", "Se suma a la tasa de Visa, como en tu extracto");
        es("Lowest", "Más baja");
        es("Highest", "Más alta");
        es("What your rates convert to", "La moneda a la que conviertes");
        es("Its last 30 days show here after a refresh", "Sus últimos 30 días aparecen aquí al actualizar");
        es("%s in %s over the last %d days: from %s to %s", "%s en %s en los últimos %d días: de %s a %s");
        es("Currency %d", "Moneda %d");
        es("City %d", "Ciudad %d");
        es("Search", "Buscar");
        es("Tap one to add it to your home screen", "Toca uno para añadirlo al inicio");
        es("World clocks on their skies", "Relojes del mundo con su cielo");
        es("Market and Visa rates", "Tasas de mercado y de Visa");
        es("SBB clock", "Reloj SBB");
        es("The Swiss railway clock", "El reloj de los trenes suizos");
        es("Calendar", "Calendario");
        es("Your week and next events", "Tu semana y próximos eventos");
        es("Sound", "Sonido");
        es("Lights that follow the music", "Luces que siguen la música");
        es("Music", "Música");
        es("Play, pause, skip and seek", "Reproduce, pausa, salta y avanza");
        es("SBB clock motion", "Movimiento del reloj SBB");
        es("Smooth", "Fluido");
        es("Second", "Segundo");
        es("Minute", "Minuto");
        es("Smooth: the second hand runs a lap in 58.5 s and the minute hand swings like the real clock. Second: one picture a second. Minute: a still picture each minute, with no notification. The clock always shows the time where you are.",
                "Fluido: el segundero da una vuelta en 58.5 s y el minutero salta como en el reloj real. Segundo: una imagen por segundo. Minuto: una imagen fija cada minuto, sin notificación. El reloj siempre muestra la hora de donde estás.");
        es("Access and live data", "Accesos y datos en vivo");
        es("Access", "Accesos");
        es("Live data", "Datos en vivo");
        es("Clocks update every minute and rates and weather about every 30 minutes, with no notification. Only moving pictures (the SBB clock's second hand, animated skies, the Sound widget) need a small notification, because Android requires one for live animation.",
                "Los relojes se actualizan cada minuto, y las tasas y el clima cada 30 minutos más o menos, sin notificación. Solo las imágenes en movimiento (el segundero del reloj SBB, los cielos animados, el widget de Sonido) necesitan una notificación pequeña, porque Android la exige para la animación en vivo.");
        es("The Calendar widget shows your next events", "El widget de Calendario muestra tus próximos eventos");
        es("For the Calendar widget. Events never leave your phone",
                "Para el widget de Calendario. Los eventos nunca salen de tu teléfono");
        es("Background", "Segundo plano");
        es("The clocks keep ticking every minute", "Los relojes siguen al día cada minuto");
        es("Battery saving may pause the clocks", "El ahorro de batería puede pausar los relojes");
        es("Screen use", "Uso de pantalla");
        es("Animations stop while another app is in front",
                "Las animaciones paran mientras hay otra app al frente");
        es("So the animations use no battery while another app is in front",
                "Para que las animaciones no gasten batería mientras hay otra app al frente");
        es("Media", "Multimedia");
        es("Sound and Music see what's playing in any app", "Sonido y Música ven lo que suena en cualquier app");
        es("For Sound and Music to see what's playing. No notifications are read",
                "Para que Sonido y Música vean lo que suena. No se lee ninguna notificación");
        es("So the lights follow the real sound (the phone's own, never the microphone)",
                "Para que las luces sigan el sonido real (el del teléfono, nunca el micrófono)");
        es("The lights follow the real sound", "Las luces siguen el sonido real");
        es("This phone keeps its sound to itself, so the lights move on their own",
                "Este teléfono no comparte su sonido, así que las luces se mueven solas");
        es("The lights follow the sound once something plays", "Las luces siguen el sonido cuando algo suena");
        es("Sound levels", "Niveles de sonido");
        es("ALLOW", "PERMITIR");
        es("Data refresh", "Actualización de datos");
        es("Not refreshed yet", "Aún sin actualizar");
        es("Last successful: %s", "Última correcta: %s");
        es("Market rate", "Tasa de mercado");
        es("Waiting for first update", "Esperando la primera actualización");
        es("Live mid-market rate from Wise", "Tasa media de mercado en vivo de Wise");
        es("Visa rate", "Tasa de Visa");
        es("Live rate from Visa", "Tasa en vivo de Visa");
        es("City scenes", "Escenas de ciudades");
        es("%d places · map © OpenStreetMap contributors, Overture Maps (ODbL) · landmarks CC0 (alexwohlbruck/landmarks) · Eiffel Tower after Florian Cassayre's drawing (MIT) · boats Kenney's Watercraft Kit (CC0) · terrain Mapzen · helicopter “HELICOPTER” by pranav27, Sketchfab (CC BY 4.0), simplified",
                "%d lugares · mapa © colaboradores de OpenStreetMap, Overture Maps (ODbL) · monumentos CC0 (alexwohlbruck/landmarks) · Torre Eiffel según el dibujo de Florian Cassayre (MIT) · barcos Kenney's Watercraft Kit (CC0) · relieve Mapzen · helicóptero “HELICOPTER” de pranav27, Sketchfab (CC BY 4.0), simplificado");
        es("Clock updates", "Actualización de relojes");
        es("Failed at %s (%s): %s", "Falló a las %s (%s): %s");
        es(" · next %s (%s)", " · próxima %s (%s)");
        es("No update yet", "Aún sin actualizar");
        es("Last %s (%s)", "Última %s (%s)");
        es("Cities", "Ciudades");
        es("All cities found", "Todas las ciudades encontradas");
        es("Long-press your home screen > Widgets > Worldly.",
                "Mantén pulsada tu pantalla de inicio > Widgets > Worldly.");
        es("CONVERTER", "CONVERSOR");
        es("Swap direction", "Invertir la conversión");
        es("With Visa %s", "Con Visa %s");
        es("Visa didn't answer: estimated as the market rate plus your bank's fee",
                "Visa no respondió: estimado con la tasa de mercado más la comisión de tu banco");
        es("No rate yet · open Worldly to refresh", "Aún sin tasa · abre Worldly y actualiza");
        es("Today", "Hoy");
        es("today", "hoy");
        es("yesterday", "ayer");
        es("%d days ago", "hace %d días");
        es("The same as %s", "Igual que %s");
        es("The same", "Igual");
        es("%s lower", "%s menos");
        es("%s higher", "%s más");
        es("%s lower than %s", "%s menos que %s");
        es("%s higher than %s", "%s más que %s");
        es("Market", "Mercado");
        es("(No title)", "(Sin título)");
        es("Today, %s  ·  Week %d", "Hoy, %s  ·  Semana %d");
        es("Calendar access needed", "Falta acceso al calendario");
        es("Tap to open settings", "Toca para abrir los ajustes");
        es("Nothing scheduled today", "Nada programado hoy");
        es("Nothing in the next 120 days", "Nada en los próximos 120 días");
        es("All day", "Todo el día");
        es("now", "ahora");
        es("in 1 minute", "en 1 minuto");
        es("in %d minutes", "en %d minutos");
        es("Media access needed", "Falta acceso a multimedia");
        es("Nothing playing", "Nada sonando");
        es("Tap to turn it on in Worldly", "Toca para activarlo en Worldly");
        es("Play something to control it here", "Pon algo para controlarlo aquí");
        es("Now playing", "Sonando");
        es("Paused", "En pausa");
        es("Music from any app lights this up", "La música de cualquier app lo enciende");
        es("Keeping widgets live", "Widgets en movimiento");
        es("Widgets running", "Widgets en marcha");
        es("Keeps the widgets moving while the screen is on",
                "Mantiene los widgets en movimiento con la pantalla encendida");
        // only the cities whose Spanish name differs
        String cities = "Abidjan=Abiyán;Abu Dhabi=Abu Dabi;Accra=Acra;Addis Ababa=Adís Abeba;Adelaide=Adelaida;Aden=Adén;"
                + "Algiers=Argel;Amman=Amán;Amsterdam=Ámsterdam;Anguilla=Anguila;Antwerp=Amberes;Araguaina=Araguaína;"
                + "Ashgabat=Asjabad;Astrakhan=Astracán;Asuncion=Asunción;Athens=Atenas;Baghdad=Bagdad;Bahia=Bahía;"
                + "Bahia Banderas=Bahía de Banderas;Bahrain=Baréin;Baku=Bakú;Basel=Basilea;Beijing=Pekín;Belem=Belém;"
                + "Belgrade=Belgrado;Belize=Belice;Berlin=Berlín;Bermuda=Bermudas;Bern=Berna;Bishkek=Biskek;Bissau=Bisáu;"
                + "Bogota=Bogotá;Brunei=Brunéi;Brussels=Bruselas;Bucharest=Bucarest;Bujumbura=Buyumbura;Busingen=Büsingen;"
                + "Cairo=El Cairo;Canary=Canarias;Cancun=Cancún;Cape Town=Ciudad del Cabo;Cape Verde=Cabo Verde;"
                + "Cayenne=Cayena;Cayman=Islas Caimán;Chisinau=Chisináu;Chita=Chitá;Ciudad Juarez=Ciudad Juárez;"
                + "Comoro=Comoras;Conakry=Conakri;Copenhagen=Copenhague;Cordoba=Córdoba;Cuiaba=Cuiabá;Curacao=Curazao;"
                + "Damascus=Damasco;Dar es Salaam=Dar es-Salam;Dhaka=Daca;Djibouti=Yibuti;Douala=Duala;Dubai=Dubái;"
                + "Dublin=Dublín;Dushanbe=Dusambé;Edinburgh=Edimburgo;Eirunepe=Eirunepé;El Aaiun=El Aaiún;Faroe=Islas Feroe;"
                + "Fiji=Fiyi;Florence=Florencia;Frankfurt=Fráncfort;Geneva=Ginebra;Gothenburg=Gotemburgo;Grenada=Granada;"
                + "Guadeloupe=Guadalupe;Guangzhou=Cantón;Guatemala City=Ciudad de Guatemala;Hamburg=Hamburgo;"
                + "Havana=La Habana;Hebron=Hebrón;Ho Chi Minh City=Ciudad Ho Chi Minh;Honolulu=Honolulú;"
                + "Indianapolis=Indianápolis;Isle of Man=Isla de Man;Istanbul=Estambul;Jakarta=Yakarta;Jerusalem=Jerusalén;"
                + "Johannesburg=Johannesburgo;Juba=Yuba;Kaliningrad=Kaliningrado;Kathmandu=Katmandú;Khartoum=Jartum;"
                + "Kinshasa=Kinsasa;Kolkata=Calcuta;Krakow=Cracovia;Kyiv=Kiev;Kyoto=Kioto;Lisbon=Lisboa;Ljubljana=Liubliana;"
                + "Lome=Lomé;London=Londres;Los Angeles=Los Ángeles;Luxembourg=Luxemburgo;Macau=Macao;Maceio=Maceió;"
                + "Magadan=Magadán;Mahe=Mahé;Maldives=Maldivas;Marquesas=Islas Marquesas;Marseille=Marsella;"
                + "Martinique=Martinica;Mauritius=Mauricio;Mazatlan=Mazatlán;Medellin=Medellín;Merida=Mérida;"
                + "Mexico City=Ciudad de México;Milan=Milán;Miquelon=Miquelón;Mogadishu=Mogadiscio;Monaco=Mónaco;"
                + "Moscow=Moscú;Mumbai=Bombay;Munich=Múnich;Muscat=Mascate;Naples=Nápoles;Nassau=Nasáu;Ndjamena=Yamena;"
                + "New York=Nueva York;Nice=Niza;Nouakchott=Nuakchot;Noumea=Numea;Ouagadougou=Uagadugú;Palau=Palaos;"
                + "Panama=Panamá;Panama City=Ciudad de Panamá;Paris=París;Philadelphia=Filadelfia;Phnom Penh=Nom Pen;"
                + "Port of Spain=Puerto España;Port-au-Prince=Puerto Príncipe;Porto-Novo=Porto Novo;Prague=Praga;"
                + "Pyongyang=Pionyang;Qatar=Catar;Reunion=Reunión;Reykjavik=Reikiavik;Rio Branco=Río Branco;"
                + "Rio de Janeiro=Río de Janeiro;Rio Gallegos=Río Gallegos;Riyadh=Riad;Rome=Roma;Rotterdam=Róterdam;"
                + "Sakhalin=Sajalín;Samarkand=Samarcanda;San Jose=San José;Santarem=Santarém;Sao Paulo=São Paulo;"
                + "Sao Tome=Santo Tomé;Saratov=Sarátov;Seoul=Seúl;Seville=Sevilla;Shanghai=Shanghái;Singapore=Singapur;"
                + "Skopje=Skopie;Sofia=Sofía;St Barthelemy=San Bartolomé;St Johns=San Juan de Terranova;"
                + "St Kitts=San Cristóbal;St Lucia=Santa Lucía;St Thomas=Santo Tomás;St Vincent=San Vicente;"
                + "Stockholm=Estocolmo;Sydney=Sídney;Tahiti=Tahití;Taipei=Taipéi;Tallinn=Tallin;Tashkent=Taskent;"
                + "Tbilisi=Tiflis;Tehran=Teherán;Thimphu=Timbu;Tirane=Tirana;Tokyo=Tokio;Tortola=Tórtola;Tripoli=Trípoli;"
                + "Tucuman=Tucumán;Tunis=Túnez;Ulaanbaatar=Ulán Bator;Urumqi=Urumchi;Vatican=Vaticano;Venice=Venecia;"
                + "Vienna=Viena;Vientiane=Vientián;Vilnius=Vilna;Volgograd=Volgogrado;Warsaw=Varsovia;Yangon=Rangún;"
                + "Yekaterinburg=Ekaterimburgo;Yerevan=Ereván;Zurich=Zúrich;";
        for (String c : cities.split(";")) CITIES.put(c.substring(0, c.indexOf('=')), c.substring(c.indexOf('=') + 1));
    }
}
