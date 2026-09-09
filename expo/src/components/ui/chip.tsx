import { Pressable, Text } from "react-native";

import { colors, controlHeight } from "@/constants/theme";

/** A selectable pill: library filters, reminder presets, part of speech. */
export function Chip({
  label,
  selected,
  onPress,
  tone = "primary",
  grow = false,
}: {
  label: string;
  selected: boolean;
  onPress: () => void;
  tone?: "primary" | "word";
  grow?: boolean;
}) {
  const fill = tone === "word" ? colors.successSoft : colors.primarySoft;
  const ink = tone === "word" ? colors.success : colors.onPrimarySoft;

  return (
    <Pressable
      accessibilityRole="radio"
      accessibilityState={{ selected }}
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        backgroundColor: selected ? fill : "transparent",
        borderColor: selected ? fill : colors.outline,
        borderCurve: "continuous",
        borderRadius: 999,
        borderWidth: 1,
        flexGrow: grow ? 1 : undefined,
        flexBasis: grow ? 0 : undefined,
        height: controlHeight.chip,
        justifyContent: "center",
        opacity: pressed ? 0.75 : 1,
        paddingHorizontal: 18,
      })}
    >
      <Text
        numberOfLines={1}
        style={{
          color: selected ? ink : colors.body,
          fontSize: 14,
          fontWeight: "600",
        }}
      >
        {label}
      </Text>
    </Pressable>
  );
}
