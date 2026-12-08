package sacompanion.pda.domain

/*
 * The names of the areas of San Andreas, used for the area label on the map screen.
 * Each line is: name|x,y,width,height;x,y,width,height... in game world units (x,y = the south-west corner).
 * Where areas overlap, the smallest one wins. Anywhere not inside a named area gets the name of its city or county.
 */

private class ZoneBox(val name: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
    val area: Float get() = (x2 - x1) * (y2 - y1)
}

private class RegionBox(val name: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float)

private val ZoneData = """
Angel Pine|-2324,-2584,360,372
Mount Chiliad|-2994,-2189,964,418;-2994,-1771,1058,521;-2994,-1250,816,135;-2997,-1115,819,144
Foster Valley|-2178,-1250,384,820;-2270,-430,476,106
Shady Creeks|-1820,-2643,594,380;-1820,-2263,188,32;-1601,-2263,375,32;-1820,-2231,594,57;-2030,-2174,804,403
Shady Cabin|-1632,-2263,31,32
Easter Bay Chemicals|-1132,-787,176,209
The Farm|-1209,-1317,301,531
Flint Intersection|-187,-1596,204,320
Flint Range|-594,-1648,407,372
Leafy Hollow|-1166,-1856,351,254
Back o Beyond|-1166,-2641,845,785
Los Santos Inlet|-321,-2224,365,500
Beacon Hill|-399,-1075,80,98
Hashbury|-2593,-222,182,276
Garcia|-2411,-222,238,487
Avispa Country Club|-2831,-430,185,75;-2361,-416,91,61;-2831,-355,561,133
Missionary Hill|-2994,-811,816,381
Easter Basin|-1794,-50,295,299;-1794,249,552,329
Doherty|-2270,-324,476,102;-2173,-222,379,278;-2173,56,166,168;-1922,56,128,168;-2173,224,379,41
Ocean Flats|-2994,-430,163,208;-2994,-222,401,499;-2994,277,127,181
Easter Tunnel|-1709,-833,263,103
Easter Bay Airport|-1794,-730,662,680;-1499,-50,552,299;-1242,249,295,329
Chinatown|-2274,578,196,166
Calton Heights|-2274,745,292,613
Battery Point|-2741,1268,208,222
Kincaid Bridge|-1339,599,126,122;-1339,721,252,107;-1213,828,126,27;-1213,855,252,95;-1087,950,126,36
Juniper Hollow|-2533,968,259,390
King's|-2411,265,418,108;-2253,373,260,85;-2329,458,336,120
Garver Bridge|-1499,696,160,132;-1499,828,286,97;-1339,925,126,25;-1339,950,252,107;-1213,1057,126,121
Paradiso|-2741,794,208,474
San Fierro Bay|-2616,1501,620,674
Cranberry Station|-2007,56,85,168
City Hall|-2867,277,274,181
Santa Flora|-2741,458,208,335
Juniper Hill|-2533,579,259,389
Palisades|-2994,459,253,880
Queens|-2593,55,182,318;-2593,373,340,85;-2533,458,204,120
Esplanade East|-1499,578,160,118;-1499,925,160,100;-1580,1025,241,151;-1620,1176,281,98
Gant Bridge|-2741,1490,125,685
Financial|-1871,745,170,431
Esplanade North|-1982,1274,458,84;-2533,1358,1009,143;-1996,1501,472,91
Downtown|-1993,265,199,313;-2078,578,579,166;-1982,744,111,282;-1700,744,201,281;-1982,1025,111,151;-1700,1025,120,151;-1982,1176,362,98
Blueberry Acres|-319,-220,423,513
The Panopticon|-947,-304,628,631
Fallen Tree|-792,-698,340,318
Flint Water|-314,-753,208,290
Martin Bridge|-222,293,100,183
The Mako Span|1664,401,121,166
Hampton Barns|603,264,158,102
Frederick Bridge|2759,296,15,298
Montgomery Intersection|1546,208,199,139;1582,347,82,54
Montgomery|1119,119,332,228;1119,347,463,73;1119,420,332,73
Hankypanky Point|2576,62,183,323
San Andreas Sound|2450,385,309,177
Fallow Bridge|434,366,169,189
Fern Ridge|508,-139,798,258
Blueberry|19,-404,330,184;104,-220,245,372
Palomino Creek|2160,-149,416,377
Hilltop Farm|967,-450,209,233
Dillimore|580,-674,281,270
Fisher's Lagoon|1916,-233,215,246
North Rock|2285,-768,485,499
Arco del Oeste|-901,2221,309,350
Sherman Reservoir|-789,1659,190,270
Bayside|-2741,2175,388,547
Bayside Marina|-2353,2275,200,200
The Sherman Dam|-968,1929,487,226
Robada Intersection|-1119,1178,257,173
Las Barrancas|-926,1398,207,236
Bayside Tunnel|-2290,2548,340,175
Valle Ocultado|-936,2611,221,236
El Quebrados|-1645,2498,273,279
Aldea Malvada|-1372,2498,95,117
Las Payasadas|-354,2580,221,236
Regular Tom|-405,1712,129,180
Las Brujas|-365,2123,157,94
El Castillo del Diablo|-208,2123,322,94;-464,2217,578,120;-464,2337,472,150;-464,2487,256,93
Lil' Probe Inn|-90,1286,243,268
The Big Ear|-410,1403,273,278
Fort Carson|-376,826,499,394
Restricted Area|-91,1655,512,468
Octane Springs|338,1228,326,427
Verdant Meadows|37,2337,398,340
Green Palms|176,1305,162,215
Hunter Quarry|337,710,523,321
Linden Side|2749,943,174,255
Caligula's Palace|2087,1544,350,159;2137,1703,300,80
Rockshore East|2537,676,365,267
Greenglass College|964,930,202,114;964,1044,233,159
Las Venturas Airport|1457,1143,320,60;1236,1203,541,680
Redsands West|1236,1883,541,259;1297,2142,480,101;1377,2243,400,99;1377,2342,327,91
Blackfield|964,1204,233,522
The Pink Swan|1817,1083,210,200
Pirates in Men's Pants|1817,1470,210,233
Starfish Casino|2437,1783,248,100;2162,1883,523,129
Come-A-Lot|2087,943,536,260
Blackfield Intersection|1166,795,209,28;1166,823,291,96;1166,919,209,125;1197,1044,118,43;1197,1087,80,76
Julius Thruway North|1704,2342,144,91;1377,2433,471,45;1377,2478,561,29;1534,2508,703,34;1534,2542,1151,11;1534,2553,314,30;1938,2553,747,30;1938,2583,747,41;2121,2624,564,2;2121,2626,377,37
The Clown's Pocket|2162,1784,275,99
Pilgrim|2437,1383,248,400
The High Roller|1817,1283,210,186
K.A.C.C. Military Fuels|2498,2626,251,235
The Four Dragons Casino|1817,864,210,219
Julius Thruway South|2377,788,160,35;1457,823,1080,40;2377,863,160,34
The Visage|1817,1703,210,160;1817,1863,289,148
The Strip|2027,864,60,839;2027,1703,110,80;2027,1783,135,80;2106,1863,56,339
Yellow Bell Golf Course|1117,2723,417,140
Sobell Rail Yards|2749,1549,174,388
Spinybed|2121,2664,377,197
LVA Freight Depot|1457,864,320,55;1375,919,402,125;1315,1044,462,43;1277,1087,500,56;1277,1143,180,20;1236,1163,221,40
Whitewood Estates|883,1726,314,517;883,2243,215,264
Julius Thruway West|1197,1164,39,978;1197,2142,100,101
Creek|2749,1938,172,731
Blackfield Chapel|1325,596,233,199;1375,795,183,28
Redsands East|1817,2012,289,190;1817,2202,194,140;1848,2342,163,136
Linden Station|2749,1199,174,349
The Emerald Isle|2011,2202,226,306
Yellow Bell Station|1377,2600,115,87
Randolph Industrial Estate|1558,596,265,227
Pilson Intersection|1098,2244,279,263
Julius Thruway East|2623,943,126,112;2685,1055,64,1147;2625,2202,124,142
Harry Gold Parkway|1777,864,40,1478
Roca Escalante|2237,2202,388,240;2237,2442,299,100
The Camel's Toe|2087,1203,553,180
Prickle Pine|1117,2508,417,75;1848,2554,90,29;1117,2583,821,17;1117,2600,260,25;1492,2600,446,24;1117,2624,260,63;1492,2624,629,63;1117,2687,1004,36;1534,2723,587,138;1534,2861,404,2
Rockshore West|1997,596,540,192;1997,788,380,35
Last Dime Motel|1823,596,174,227
Old Venturas Strip|2162,2013,523,189
Royal Casino|2087,1383,350,160
Rodeo|72,-1684,575,280;225,-1404,422,35;334,-1369,313,77;466,-1292,181,57
Richman|72,-1403,153,34;72,-1369,262,77;72,-1292,394,57;72,-1235,575,117;72,-1118,715,110;321,-1008,466,54;321,-954,447,94;321,-860,366,92;321,-768,379,94
Market|926,-1576,444,160;787,-1416,583,6;866,-1410,504,100;952,-1310,418,180
Las Colinas|2185,-1153,96,18;2185,-1135,562,9;2056,-1126,691,6;2056,-1120,903,20;1994,-1100,965,155;1994,-945,287,11;1994,-934,132,14
Temple|952,-1130,426,104;952,-1026,439,89;1096,-937,295,11;1096,-926,261,16
Vinewood|647,-1415,140,105;647,-1310,305,192;787,-1118,165,164
East Los Santos|2222,-1628,410,134;2266,-1494,366,40;2266,-1454,315,82;2281,-1372,300,237
Verdant Bluffs|930,-2488,319,309;930,-2179,762,173;1073,-2006,619,164
Mulholland Intersection|1463,-1149,349,381
Glen Park|1812,-1449,184,99;1812,-1350,244,250;1812,-1100,182,127
Idlewood|1812,-1852,410,358;1812,-1494,312,45
Jefferson|2124,-1494,142,45;1996,-1449,270,77;1996,-1372,285,22;2056,-1350,225,196;2056,-1154,129,28
Los Flores|2581,-1454,51,61;2581,-1393,166,258
Mulholland|768,-954,184,17;768,-937,328,27;1357,-925,106,15;768,-910,695,50;687,-860,776,92;737,-768,405,94;1269,-768,398,94;861,-674,295,74;1269,-674,398,75;1269,-600,398,148;1281,-452,360,162
East Beach|2632,-1852,327,459;2747,-1393,212,273
Los Santos International|1382,-2730,819,336;1249,-2394,840,215
Market Station|787,-1410,79,100
Commerce|1323,-1842,378,120;1323,-1722,117,145;1583,-1722,175,145;1370,-1577,442,147;1370,-1430,93,46
Downtown Los Santos|1463,-1430,349,46;1370,-1384,442,234;1370,-1150,93,20;1378,-1130,85,104;1391,-1026,72,100
Ocean Docks|2201,-2730,123,336;2373,-2696,436,302;2089,-2394,235,92;2373,-2394,436,65;2089,-2302,870,67;2201,-2235,758,109;2201,-2126,502,31;2324,-2095,379,36
Little Mexico|1701,-1842,111,120;1758,-1722,54,145
Marina|647,-1804,204,227;647,-1577,279,161
Willowfield|2089,-2234,112,55;1970,-2179,231,84;1970,-2095,354,36;1970,-2059,733,207
Conference Center|1073,-1842,250,38;1046,-1804,277,82
Pershing Square|1440,-1722,143,145
El Corona|1692,-2179,278,208;1812,-1971,158,39;1692,-1932,278,80;1692,-1852,120,10
Santa Maria Beach|72,-2173,575,489
Playa del Seville|2703,-2125,256,273
Ganton|2222,-1851,410,223
Unity Station|1692,-1971,120,39
Verona Beach|647,-2173,283,167;647,-2006,426,202;851,-1804,195,82;851,-1722,472,145
""".trimIndent()

private val Zones: List<ZoneBox> by lazy {
    val list = ArrayList<ZoneBox>()
    for (line in ZoneData.lines()) {
        if (line.isBlank()) continue
        val name = line.substringBefore('|')
        for (box in line.substringAfter('|').split(';')) {
            val v = box.split(',')
            val x = v[0].toFloat()
            val y = v[1].toFloat()
            list.add(ZoneBox(name, x, y, x + v[2].toFloat(), y + v[3].toFloat()))
        }
    }
    list
}

/** The big regions, used where no named area covers the spot. */
private val Regions = listOf(
    RegionBox("Las Venturas", 869.46f, 596.35f, 2997.06f, 2993.87f),
    RegionBox("Los Santos", 44.62f, -2892.97f, 2997.06f, -768.02f),
    RegionBox("Red County", -1213.91f, -768.02f, 2997.06f, 596.35f),
    RegionBox("Whetstone", -2997.47f, -2892.97f, -1213.91f, -1115.58f),
    RegionBox("Flint County", -1213.91f, -2892.97f, 44.62f, -768.02f),
    RegionBox("Bone County", -480.54f, 596.35f, 869.46f, 2993.87f),
    RegionBox("Tierra Robada", -2997.47f, 1659.68f, -480.54f, 2993.87f),
    RegionBox("Tierra Robada", -1213.91f, 596.35f, -480.54f, 1659.68f),
    RegionBox("San Fierro", -2997.47f, -1115.58f, -1213.91f, 1659.68f),
)

/** The name of the area at a game world position, like the area name the game shows on its map. Empty if outside the map. */
fun zoneNameAt(x: Float, y: Float): String {
    if (sacompanion.pda.PdaGame.isViceCity) return sacompanion.pda.PdaGame.viceCityZone(x, y)
    var best: ZoneBox? = null
    for (z in Zones) {
        if (x >= z.x1 && x <= z.x2 && y >= z.y1 && y <= z.y2) {
            if (best == null || z.area < best.area) best = z
        }
    }
    if (best != null) return best.name
    for (r in Regions) {
        if (x >= r.x1 && x <= r.x2 && y >= r.y1 && y <= r.y2) return r.name
    }
    return ""
}
