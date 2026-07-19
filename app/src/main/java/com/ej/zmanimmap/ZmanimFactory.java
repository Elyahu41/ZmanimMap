package com.ej.zmanimmap;

import com.kosherjava.zmanim.ComprehensiveZmanimCalendar;
import com.kosherjava.zmanim.util.GeoLocation;
import com.kosherjava.zmanim.util.Zman;

import java.util.ArrayList;
import java.util.List;

public class ZmanimFactory {

    public static List<Zman> calculate(GeoLocation location) {
        ComprehensiveZmanimCalendar czc = new ComprehensiveZmanimCalendar(location);

        List<Zman> zmanim = new ArrayList<>();
        zmanim.add(new Zman(czc.getAlos16Point1Degrees(), location, "Alos 16.1°"));
        zmanim.add(new Zman(czc.getMisheyakir10Point2Degrees(), location, "Misheyakir 10.2°"));
        zmanim.add(new Zman(czc.getSeaLevelSunrise(), location, "Sunrise (Sea Level)"));
        zmanim.add(new Zman(czc.getSofZmanShmaMGA72Minutes(), location, "Sof Zman Shma MG\"A 72 Minutes"));
        zmanim.add(new Zman(czc.getSofZmanShmaGRA(), location, "Sof Zman Shma GR\"A"));
        zmanim.add(new Zman(czc.getSofZmanTfilaMGA72Minutes(), location, "Sof Zman Tfila MG\"A 72 Minutes"));
        zmanim.add(new Zman(czc.getSofZmanTfilaGRA(), location, "Sof Zman Tfila GR\"A"));
        zmanim.add(new Zman(czc.getSunTransit(), location, "Chatzos Hayom Astronomical"));
        zmanim.add(new Zman(czc.getMinchaGedolaGRA(), location, "Mincha Gedola GR\"A"));
        zmanim.add(new Zman(czc.getMinchaKetanaGRA(), location, "Mincha Ketana GR\"A"));
        zmanim.add(new Zman(czc.getPlagHaminchaGRA(), location, "Plag Hamincha GR\"A"));
        zmanim.add(new Zman(czc.getSeaLevelSunset(), location, "Sunset (Sea Level)"));
        zmanim.add(new Zman(czc.getTzaisGeonim8Point5Degrees(), location, "Tzais Geonim 8.5°"));
        zmanim.add(new Zman(czc.getTzais72Minutes(), location, "Tzais 72 Minutes"));

        return zmanim;
    }
}
