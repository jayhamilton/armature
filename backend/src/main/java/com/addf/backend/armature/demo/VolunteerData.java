package com.addf.backend.armature.demo;

import java.util.List;
import java.util.Map;

/**
 * The Volunteers demo service's data: one food drive on Saturday, December 12, 2026. The drive's totals are counted from
 * its shifts, so the two always agree. The guides site's landing page tells the same story
 * ({@code docs/site/src/landing}); change both together.
 */
final class VolunteerData {

    static final String VOLUNTEERS = "/demo/volunteers";

    private static final String DRIVE = "drive-2026-12-12";

    private record Shift(String id, String time, String name, String role, int filled, int needed) {

        int open() {
            return needed - filled;
        }
    }

    private static final List<Shift> SHIFTS = List.of(
            new Shift("shift-setup", "8 am", "Set up", "helpers", 6, 6),
            new Shift("shift-sorting", "10 am", "Sorting", "helpers", 8, 8),
            new Shift("shift-handing-out", "12 pm", "Handing out", "helpers", 6, 6),
            new Shift("shift-delivery", "1 pm", "Delivery", "drivers", 2, 4));

    private VolunteerData() {
    }

    static List<Map<String, Object>> drives() {
        int filled = SHIFTS.stream().mapToInt(Shift::filled).sum();
        int needed = SHIFTS.stream().mapToInt(Shift::needed).sum();
        String stillNeeded = SHIFTS.stream().filter(shift -> shift.open() > 0)
                .map(shift -> shift.open() + " " + shift.role() + " needed at " + shift.time())
                .reduce((first, second) -> first + ", " + second).orElse("Every place is filled");
        return List.of(DemoData.item(VOLUNTEERS + "/drive", DRIVE, "FoodDrive",
                "name", "Saturday food drive",
                "date", "2026-12-12",
                "filled", filled,
                "needed", needed,
                "placesFilled", filled + " of " + needed,
                "stillNeeded", stillNeeded));
    }

    static List<Map<String, Object>> shifts() {
        return SHIFTS.stream().map(shift -> DemoData.item(VOLUNTEERS + "/shift", shift.id(), "VolunteerShift",
                "time", shift.time(),
                "name", shift.name(),
                "role", shift.role(),
                "filled", shift.filled(),
                "needed", shift.needed(),
                "drive", Map.of("id", DRIVE, "href", VOLUNTEERS + "/drive/" + DRIVE))).toList();
    }

    /** People who have driven before and are free for the delivery shift. */
    static List<Map<String, Object>> drivers() {
        return List.of(
                driver("vol-dana", "Dana", "2026-11-14"),
                driver("vol-luis", "Luis", "2026-11-14"),
                driver("vol-mei", "Mei", "2026-10-10"));
    }

    private static Map<String, Object> driver(String id, String name, String lastDrove) {
        return DemoData.item(VOLUNTEERS + "/driver", id, "Volunteer",
                "name", name, "freeAt", "1 pm", "lastDrove", lastDrove);
    }
}
