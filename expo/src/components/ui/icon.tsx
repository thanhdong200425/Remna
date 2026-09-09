import { MaterialCommunityIcons } from "@expo/vector-icons";
import { View } from "react-native";

import { colors } from "@/constants/theme";

/**
 * Screens name icons by role, never by glyph, so the underlying set can be
 * swapped without touching a screen.
 */
export type IconName =
  | "home"
  | "library"
  | "add"
  | "image"
  | "calendar"
  | "word"
  | "clock"
  | "pin"
  | "bell"
  | "notes"
  | "search"
  | "sparkle"
  | "check"
  | "alert"
  | "trash"
  | "back"
  | "close"
  | "more"
  | "chevron"
  | "chevronDown"
  | "chevronUp"
  | "external"
  | "resume"
  | "timezone"
  | "lock";

type Glyph = React.ComponentProps<typeof MaterialCommunityIcons>["name"];

const GLYPH: Record<IconName, Glyph> = {
  home: "home-outline",
  library: "format-list-bulleted",
  add: "plus",
  image: "image-outline",
  calendar: "calendar-blank-outline",
  word: "book-open-outline",
  clock: "clock-outline",
  pin: "map-marker-outline",
  bell: "bell-outline",
  notes: "text",
  search: "magnify",
  sparkle: "star-four-points-outline",
  check: "check",
  alert: "alert-circle-outline",
  trash: "trash-can-outline",
  back: "chevron-left",
  close: "close",
  more: "dots-vertical",
  chevron: "chevron-right",
  chevronDown: "chevron-down",
  chevronUp: "chevron-up",
  external: "open-in-new",
  resume: "restore",
  timezone: "earth",
  lock: "lock-outline",
};

export function Icon({
  name,
  size = 24,
  color = colors.heading,
}: {
  name: IconName;
  size?: number;
  color?: string;
}) {
  // The glyph is a private-use character, so a screen reader would read it as
  // gibberish. Every icon here is decorative — its meaning belongs to the
  // labelled parent — and hiding the wrapper keeps the glyph out of both its
  // own node and any label Android composes from child text.
  return (
    <View
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
    >
      <MaterialCommunityIcons
        accessible={false}
        color={color}
        name={GLYPH[name]}
        size={size}
      />
    </View>
  );
}
