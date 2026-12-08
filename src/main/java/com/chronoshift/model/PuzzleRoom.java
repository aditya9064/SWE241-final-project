package com.chronoshift.model;

import java.util.*;

/** Immutable level geometry shared by collision rules, replay spawn points and the renderer. */
public final class PuzzleRoom {
  public enum Theme {
    RESEARCH,
    REACTOR,
    VAULT,
    OBSERVATORY,
    BLINDSPOT,
    WATCHTOWER,
    RIFT,
    FOUNDRY,
    SWITCHYARD,
    INTERFERENCE,
    ARCHIVE,
    SINGULARITY
  }

  private final int number;
  private final String title, subtitle, briefing;
  private final Theme theme;
  private final List<String> tiles;
  private final Position start, key, gate, exit;
  private final Map<String, Position> plates;
  private final int maxEchoes;
  private final int moveLimit;
  private final Map<Character, DoorRule> doorRules;
  private final Map<Character, Position> doors;

  private PuzzleRoom(
      int number,
      String title,
      String subtitle,
      String briefing,
      Theme theme,
      List<String> tiles,
      int maxEchoes,
      boolean startIsPlateC) {
    this(number, title, subtitle, briefing, theme, tiles, maxEchoes, startIsPlateC, Map.of());
  }

  private PuzzleRoom(
      int number,
      String title,
      String subtitle,
      String briefing,
      Theme theme,
      List<String> tiles,
      int maxEchoes,
      boolean startIsPlateC,
      Map<Character, DoorRule> rules) {
    this(number, title, subtitle, briefing, theme, tiles, maxEchoes, startIsPlateC, rules, 0);
  }

  private PuzzleRoom(
      int number,
      String title,
      String subtitle,
      String briefing,
      Theme theme,
      List<String> tiles,
      int maxEchoes,
      boolean startIsPlateC,
      Map<Character, DoorRule> rules,
      int moveLimit) {
    this.moveLimit = moveLimit;
    this.doorRules = Map.copyOf(rules);
    this.number = number;
    this.title = title;
    this.subtitle = subtitle;
    this.briefing = briefing;
    this.theme = theme;
    this.tiles = List.copyOf(tiles);
    this.maxEchoes = maxEchoes;
    Map<Character, Position> markers = new HashMap<>();
    for (int y = 0; y < tiles.size(); y++) {
      if (tiles.get(y).length() != tiles.get(0).length())
        throw new IllegalArgumentException("Ragged room " + number);
      for (int x = 0; x < tiles.get(y).length(); x++) {
        char tile = tiles.get(y).charAt(x);
        if (("SKGXABC".indexOf(tile) >= 0 || rules.containsKey(tile))
            && markers.put(tile, new Position(x, y)) != null)
          throw new IllegalArgumentException("Duplicate marker: " + tile);
      }
    }
    start = Objects.requireNonNull(markers.get('S'));
    exit = Objects.requireNonNull(markers.get('X'));
    // Rift chambers have no key or gate: reaching the exit is enough.
    key = markers.get('K');
    gate = markers.get('G');
    if ((key == null) != (gate == null) || (key == null && number < RIFT_BASE))
      throw new IllegalArgumentException("Room " + number + " needs both a key and a gate");
    Map<String, Position> pads = new LinkedHashMap<>();
    for (char c : "ABC".toCharArray())
      if (markers.containsKey(c)) pads.put(String.valueOf(c), markers.get(c));
    if (startIsPlateC) pads.put("C", start);
    plates = Collections.unmodifiableMap(pads);
    Map<Character, Position> internalDoors = new LinkedHashMap<>();
    for (char id : new TreeMap<>(rules).keySet())
      internalDoors.put(id, Objects.requireNonNull(markers.get(id), "Missing door " + id));
    doors = Collections.unmodifiableMap(internalDoors);
    if (exitPlates().size() != (number <= 3 ? maxEchoes : 0))
      throw new IllegalArgumentException("Missing plate in room " + number);
  }

  public int number() {
    return number;
  }

  public String title() {
    return title;
  }

  public String subtitle() {
    return subtitle;
  }

  public String briefing() {
    return briefing;
  }

  public int maxEchoes() {
    return maxEchoes;
  }

  public Theme theme() {
    return theme;
  }

  public Position start() {
    return start;
  }

  public Position key() {
    return key;
  }

  public Position gate() {
    return gate;
  }

  public Position exit() {
    return exit;
  }

  public Position plate(String id) {
    return plates.get(id);
  }

  public Map<String, Position> plates() {
    return plates;
  }

  public List<String> tiles() {
    return tiles;
  }

  public int width() {
    return tiles.get(0).length();
  }

  public int height() {
    return tiles.size();
  }

  public char tile(Position p) {
    return p.x() < 0 || p.y() < 0 || p.x() >= width() || p.y() >= height()
        ? ' '
        : tiles.get(p.y()).charAt(p.x());
  }

  public boolean walkable(Position p) {
    return ".SKGXABC".indexOf(tile(p)) >= 0 || doorRules.containsKey(tile(p));
  }

  public List<Position> exitPlates() {
    return "ABC"
        .substring(0, number <= 3 ? maxEchoes : 0)
        .chars()
        .mapToObj(c -> plates.get(String.valueOf((char) c)))
        .filter(Objects::nonNull)
        .toList();
  }

  public String plateName(Position p) {
    return plates.entrySet().stream()
        .filter(e -> e.getValue().equals(p))
        .map(Map.Entry::getKey)
        .findFirst()
        .orElse("");
  }

  public boolean legacyArtwork() {
    return theme == Theme.RESEARCH;
  }

  public double cellWidth() {
    return legacyArtwork() ? 84 : Math.min(66, 858.0 / (width() - 1));
  }

  public double cellHeight() {
    return legacyArtwork() ? 79 : Math.min(64, 448.0 / (height() - 1));
  }

  public double pixelX(Position p) {
    return legacyArtwork()
        ? 106 + p.x() * 84
        : (962 - (width() - 1) * cellWidth()) / 2.0 + p.x() * cellWidth();
  }

  public double pixelY(Position p) {
    return legacyArtwork() ? 191 + p.y() * 79 : 134 + p.y() * cellHeight();
  }

  public double actorHeight() {
    return legacyArtwork() ? 116 : cellHeight() * 1.2;
  }

  public boolean timingPuzzle() {
    return number > 3;
  }

  /** Paradox Sector: from chamber 4 on, echoes can see the player. Not inside the Rift. */
  public boolean vision() {
    return number >= PARADOX_START && !rift();
  }

  public boolean rift() {
    return number >= RIFT_BASE;
  }

  /** Rift chambers swap left/right and up/down. */
  public boolean mirrored() {
    return rift();
  }

  /** 0 means no limit. */
  public int moveLimit() {
    return moveLimit;
  }

  public Map<Character, Position> doors() {
    return doors;
  }

  public DoorRule doorRule(char id) {
    return doorRules.get(id);
  }

  public String difficulty() {
    return switch (number) {
      case 1 -> "INTRO";
      case 2 -> "BRANCHES";
      case 3 -> "MULTI-ECHO";
      case 4 -> "LOOK AWAY";
      case 5 -> "BLIND SPOT";
      case 6 -> "WATCHTOWER";
      case 7 -> "RELEASE";
      case 8 -> "ALTERNATE";
      case 9 -> "SYNCHRONIZE";
      case 10 -> "ESCORT";
      case 11 -> "MASTER";
      default -> "RIFT";
    };
  }

  public String accent() {
    return switch (theme) {
      case RESEARCH -> "#66f9f0";
      case REACTOR -> "#ffbf57";
      case VAULT -> "#bc82ff";
      case OBSERVATORY -> "#ff8a5c";
      case BLINDSPOT -> "#ffd166";
      case WATCHTOWER -> "#ff5c7a";
      case RIFT -> "#ff4fd8";
      case FOUNDRY -> "#ff9e78";
      case SWITCHYARD -> "#6cf7ca";
      case INTERFERENCE -> "#91baff";
      case ARCHIVE -> "#e6a9ff";
      case SINGULARITY -> "#ff719f";
    };
  }

  public double hue() {
    return switch (theme) {
      case FOUNDRY -> -.15;
      case SWITCHYARD -> .4;
      case INTERFERENCE -> -.25;
      case ARCHIVE -> -.18;
      case SINGULARITY -> .35;
      case OBSERVATORY -> -.08;
      case BLINDSPOT -> .12;
      case WATCHTOWER -> -.3;
      case RIFT -> .55;
      default -> 0;
    };
  }

  private static Position p(int x, int y) {
    return new Position(x, y);
  }

  private static Map<Character, Position> markers(String text) {
    Map<Character, Position> result = new LinkedHashMap<>();
    for (String token : text.split(" ")) {
      String[] xy = token.substring(2).split(",");
      result.put(token.charAt(0), p(Integer.parseInt(xy[0]), Integer.parseInt(xy[1])));
    }
    return result;
  }

  /**
   * Carve connected corridor polylines and derive a one-tile wall around their actual footprint.
   */
  private static List<String> blueprint(
      int width, int height, String features, List<List<Position>> paths) {
    char[][] map = new char[height][width];
    for (char[] row : map) Arrays.fill(row, ' ');
    Set<Position> floor = new HashSet<>();
    for (List<Position> path : paths) {
      Position at = path.get(0);
      floor.add(at);
      for (Position goal : path.subList(1, path.size())) {
        if (at.x() != goal.x() && at.y() != goal.y())
          throw new IllegalArgumentException("Diagonal corridor");
        while (!at.equals(goal)) {
          at = at.step(Integer.signum(goal.x() - at.x()), Integer.signum(goal.y() - at.y()));
          floor.add(at);
        }
      }
    }
    for (Position at : floor)
      for (int dy = -1; dy <= 1; dy++)
        for (int dx = -1; dx <= 1; dx++) {
          Position n = at.step(dx, dy);
          if (n.x() >= 0 && n.x() < width && n.y() >= 0 && n.y() < height) map[n.y()][n.x()] = '#';
        }
    for (Position at : floor) map[at.y()][at.x()] = '.';
    for (var feature : markers(features).entrySet()) {
      Position at = feature.getValue();
      if (!floor.contains(at))
        throw new IllegalArgumentException("Marker outside corridor: " + feature.getKey());
      map[at.y()][at.x()] = feature.getKey();
    }
    return Arrays.stream(map).map(String::new).toList();
  }

  private static List<String> originalMap() {
    char[][] m = new char[6][10];
    for (char[] row : m) Arrays.fill(row, '.');
    for (Position p :
        List.of(
            new Position(0, 0),
            new Position(3, 0),
            new Position(6, 0),
            new Position(7, 0),
            new Position(0, 5),
            new Position(6, 3),
            new Position(5, 2),
            new Position(6, 2),
            new Position(7, 2),
            new Position(8, 2),
            new Position(9, 2),
            new Position(5, 3),
            new Position(7, 3),
            new Position(9, 3))) m[p.y()][p.x()] = '#';
    m[3][3] = 'S';
    m[0][5] = 'K';
    m[0][8] = 'G';
    m[3][8] = 'X';
    m[3][1] = 'A';
    m[5][5] = 'B';
    return Arrays.stream(m).map(String::new).toList();
  }

  private static final List<PuzzleRoom> ROOMS =
      List.of(
          new PuzzleRoom(
              1,
              "The first echo",
              "TEMPORAL RESEARCH / SECTOR 01",
              "Stand on plate A, then press E. Your echo repeats your route. Collect the key, enter"
                  + " the red gate, then escape.",
              Theme.RESEARCH,
              originalMap(),
              1,
              true),
          new PuzzleRoom(
              2,
              "Reactor split",
              "REACTOR CONTROL / SECTOR 02",
              "Take the west corridors to A and the lower passage to B. Record both routes."
                  + " Retrieve the north key, then reach the east gates.",
              Theme.REACTOR,
              List.of(
                  "############",
                  "#.A...K...G#",
                  "#.###.####.#",
                  "#...#RR#...#",
                  "###.#RR#.#.#",
                  "#...#...B#.#",
                  "#S....#...X#",
                  "############"),
              2,
              false),
          new PuzzleRoom(
              3,
              "The prism vault",
              "CHRONO VAULT / SECTOR 03",
              "Three wings, three recordings. Leave echoes on west A, south B and east C. Recover"
                  + " the key and unlock the north vault.",
              Theme.VAULT,
              List.of(
                  "    #####    ",
                  "    #.G.#    ",
                  "#####...#####",
                  "#...#.V.#..C#",
                  "#A..K...#...#",
                  "####..S.....#",
                  "   #..#..B..#",
                  "   #X.#######"),
              3,
              false),
          new PuzzleRoom(
              4,
              "Don't look back",
              "PARADOX OBSERVATORY / SECTOR 04",
              "Your echo can see 3 tiles ahead. If it sees you: paradox. Hold A, then bump into a"
                  + " wall so your echo looks away.",
              Theme.OBSERVATORY,
              blueprint(
                  10,
                  6,
                  "S:1,4 K:2,1 G:3,1 A:6,3 X:8,1",
                  List.of(List.of(p(1, 4), p(1, 1), p(8, 1)), List.of(p(1, 4), p(6, 4), p(6, 1)))),
              1,
              false),
          new PuzzleRoom(
              5,
              "Blind spot",
              "PARADOX CORRIDOR / SECTOR 05",
              "Echoes only see forward. Hold B for the key shutter, then hide out of sight while"
                  + " your echo walks past. Follow behind it.",
              Theme.BLINDSPOT,
              blueprint(
                  12,
                  6,
                  "S:2,3 B:1,3 b:4,2 K:4,1 A:10,3 G:9,2 X:9,1",
                  List.of(
                      List.of(p(1, 3), p(10, 3)),
                      List.of(p(4, 3), p(4, 1)),
                      List.of(p(7, 3), p(7, 4)),
                      List.of(p(9, 3), p(9, 1)))),
              1,
              false,
              Map.of('b', DoorRule.held("B"))),
          new PuzzleRoom(
              6,
              "Watchtower",
              "PARADOX JUNCTION / SECTOR 06",
              "Plate A sits on a crossroads, so your echo cannot bump to look away. Choose which"
                  + " way it arrives. B opens shutter b.",
              Theme.WATCHTOWER,
              blueprint(
                  13,
                  9,
                  "S:6,7 K:1,4 A:6,4 B:11,4 G:6,2 b:9,1 X:11,1",
                  List.of(
                      List.of(p(6, 7), p(6, 1), p(11, 1)), List.of(p(1, 4), p(11, 4)))),
              2,
              false,
              Map.of('b', DoorRule.held("B"))),
          new PuzzleRoom(
              7,
              "The release lock",
              "FOUNDRY / SECTOR 07",
              "Open the red gate with A, then release A for shutter a. Record a short hold and step"
                  + " off. Parking your echo will trap you.",
              Theme.FOUNDRY,
              blueprint(
                  13,
                  8,
                  "S:1,3 K:2,1 G:3,1 X:11,1 A:3,5 a:7,1",
                  List.of(List.of(p(1, 3), p(1, 1), p(11, 1)), List.of(p(1, 3), p(1, 5), p(3, 5)))),
              1,
              false,
              Map.of('a', DoorRule.clear("A"))),
          new PuzzleRoom(
              8,
              "Switchback relay",
              "SWITCHYARD / SECTOR 08",
              "One echo must visit A, B, A, then B. Record pauses at each stop. Cross the matching"
                  + " shutters during each handoff.",
              Theme.SWITCHYARD,
              blueprint(
                  13,
                  9,
                  "S:1,5 K:1,1 G:2,1 X:10,1 A:3,6 B:5,6 a:4,1 b:6,1 c:6,3",
                  List.of(
                      List.of(p(1, 5), p(1, 1), p(6, 1), p(6, 3), p(8, 3), p(8, 1), p(10, 1)),
                      List.of(p(1, 5), p(1, 6), p(5, 6)))),
              1,
              false,
              Map.of('a', DoorRule.held("B"), 'b', DoorRule.held("A"), 'c', DoorRule.held("B"))),
          new PuzzleRoom(
              9,
              "Phase alignment",
              "INTERFERENCE LAB / SECTOR 09",
              "Delay the shorter A route to match B. Both plates must overlap for i, then both must"
                  + " clear for o. Use recorded waits.",
              Theme.INTERFERENCE,
              blueprint(
                  13,
                  9,
                  "S:5,6 K:5,4 G:5,3 X:10,2 A:2,5 B:10,4 i:5,1 o:7,1",
                  List.of(
                      List.of(p(5, 6), p(5, 1), p(9, 1), p(9, 2), p(10, 2)),
                      List.of(p(5, 6), p(2, 6), p(2, 5)),
                      List.of(p(5, 6), p(9, 6), p(9, 4), p(10, 4)))),
              2,
              false,
              Map.of('i', DoorRule.all("AB"), 'o', DoorRule.none("AB"))),
          new PuzzleRoom(
              10,
              "The moving bridge",
              "ECHO ARCHIVE / SECTOR 10",
              "Escort yourself through a, b and c as one echo travels A to B to C. Record holds"
                  + " along its journey; wait to meet each window.",
              Theme.ARCHIVE,
              blueprint(
                  15,
                  9,
                  "S:1,6 K:1,3 G:2,3 X:12,3 A:4,7 B:8,7 C:12,7 a:3,1 b:5,1 c:7,3",
                  List.of(
                      List.of(
                          p(1, 6), p(1, 3), p(3, 3), p(3, 1), p(7, 1), p(7, 3), p(9, 3), p(9, 4),
                          p(11, 4), p(11, 3), p(12, 3)),
                      List.of(p(1, 6), p(1, 7), p(12, 7)))),
              1,
              false,
              Map.of('a', DoorRule.held("A"), 'b', DoorRule.held("B"), 'c', DoorRule.held("C"))),
          new PuzzleRoom(
              11,
              "Singularity protocol",
              "SINGULARITY / SECTOR 11",
              "Pass q with one plate on, r with both on, then s with both off. Shutter p pulses on"
                  + " beats 2–3 of six. Align both recordings.",
              Theme.SINGULARITY,
              blueprint(
                  15,
                  9,
                  "S:7,7 K:7,6 G:7,5 X:13,3 A:3,7 B:11,7 q:7,3 r:10,3 p:10,2 s:10,1",
                  List.of(
                      List.of(p(7, 7), p(7, 3), p(10, 3), p(10, 1), p(13, 1), p(13, 3)),
                      List.of(p(7, 7), p(3, 7)),
                      List.of(p(7, 7), p(11, 7)))),
              2,
              false,
              Map.of(
                  'q',
                  DoorRule.xor("AB"),
                  'r',
                  DoorRule.all("AB"),
                  'p',
                  DoorRule.pulse(6, 1, 2),
                  's',
                  DoorRule.none("AB"))));

  /** First chamber number where echoes can see you. */
  public static final int PARADOX_START = 4;

  /** Rift chambers are numbered from here so they never collide with the campaign. */
  public static final int RIFT_BASE = 101;

  private static final List<PuzzleRoom> RIFTS =
      List.of(
          new PuzzleRoom(
              101,
              "Mirror walk",
              "PARADOX RIFT",
              "Controls are mirrored. Reach the exit before your moves run out.",
              Theme.RIFT,
              blueprint(
                  9, 7, "S:1,1 X:7,5", List.of(List.of(p(1, 1), p(4, 1), p(4, 5), p(7, 5)))),
              0,
              false,
              Map.of(),
              12),
          new PuzzleRoom(
              102,
              "Pulse gate",
              "PARADOX RIFT",
              "Mirrored controls. The shutter opens on beat 3 of every 4.",
              Theme.RIFT,
              blueprint(10, 5, "S:1,2 p:5,2 X:8,2", List.of(List.of(p(1, 2), p(8, 2)))),
              0,
              false,
              Map.of('p', DoorRule.pulse(4, 2, 1)),
              12),
          new PuzzleRoom(
              103,
              "Twin shutters",
              "PARADOX RIFT",
              "Mirrored controls. Two shutters pulse out of step. Time both.",
              Theme.RIFT,
              blueprint(
                  10,
                  7,
                  "S:1,1 p:4,1 q:8,3 X:8,5",
                  List.of(List.of(p(1, 1), p(8, 1), p(8, 5)))),
              0,
              false,
              Map.of('p', DoorRule.pulse(3, 0, 1), 'q', DoorRule.pulse(3, 2, 1)),
              15),
          new PuzzleRoom(
              104,
              "False paths",
              "PARADOX RIFT",
              "Mirrored controls and dead ends. Very few spare moves.",
              Theme.RIFT,
              blueprint(
                  9,
                  7,
                  "S:4,5 X:7,1",
                  List.of(
                      List.of(p(4, 5), p(4, 1), p(7, 1)),
                      List.of(p(4, 3), p(1, 3)),
                      List.of(p(4, 1), p(1, 1)),
                      List.of(p(4, 5), p(7, 5)))),
              0,
              false,
              Map.of(),
              9),
          new PuzzleRoom(
              105,
              "Echo bridge",
              "PARADOX RIFT",
              "Mirrored controls. Record a quick echo onto A to open shutter a, then cross.",
              Theme.RIFT,
              blueprint(
                  10,
                  6,
                  "S:1,1 A:1,4 a:5,1 X:8,1",
                  List.of(List.of(p(1, 1), p(8, 1)), List.of(p(1, 1), p(1, 4)))),
              1,
              false,
              Map.of('a', DoorRule.held("A")),
              13));

  public static List<Integer> riftNumbers() {
    return RIFTS.stream().map(PuzzleRoom::number).toList();
  }

  public static int count() {
    return ROOMS.size();
  }

  public static PuzzleRoom of(int number) {
    if (number >= RIFT_BASE && number < RIFT_BASE + RIFTS.size())
      return RIFTS.get(number - RIFT_BASE);
    if (number < 1 || number > ROOMS.size())
      throw new IllegalArgumentException("Unknown room: " + number);
    return ROOMS.get(number - 1);
  }
}
