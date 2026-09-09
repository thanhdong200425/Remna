import { Pressable } from "react-native";

import { Icon, type IconName } from "@/components/ui/icon";
import { colors, shadows } from "@/constants/theme";

/** The circular white chip used for back and screen actions in the top bar. */
export function IconButton({
  icon,
  label,
  onPress,
  tint = colors.heading,
}: {
  icon: IconName;
  label: string;
  onPress: () => void;
  tint?: string;
}) {
  return (
    <Pressable
      accessibilityLabel={label}
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        backgroundColor: colors.card,
        borderCurve: "continuous",
        borderRadius: 999,
        height: 44,
        justifyContent: "center",
        opacity: pressed ? 0.7 : 1,
        width: 44,
        ...shadows.chip,
      })}
    >
      <Icon color={tint} name={icon} size={22} />
    </Pressable>
  );
}
