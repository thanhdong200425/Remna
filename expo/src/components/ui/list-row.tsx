import { Pressable, Text, View } from "react-native";

import { Icon } from "@/components/ui/icon";
import { kindTone } from "@/components/ui/type-badge";
import { colors, radii, shadows } from "@/constants/theme";
import type { AnalysisKind } from "@/types/analysis";

export function ListRow({
  kind,
  title,
  subtitle,
  onPress,
}: {
  kind: AnalysisKind;
  title: string;
  subtitle: string;
  onPress: () => void;
}) {
  const tone = kindTone[kind];
  return (
    <Pressable
      accessibilityLabel={`${tone.label}: ${title}. ${subtitle}`}
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        backgroundColor: colors.card,
        borderCurve: "continuous",
        borderRadius: radii.card - 2,
        flexDirection: "row",
        gap: 14,
        opacity: pressed ? 0.85 : 1,
        padding: 14,
        ...shadows.card,
      })}
    >
      <View
        style={{
          alignItems: "center",
          backgroundColor: tone.background,
          borderCurve: "continuous",
          borderRadius: 14,
          height: 44,
          justifyContent: "center",
          width: 44,
        }}
      >
        <Icon color={tone.color} name={tone.icon} size={22} />
      </View>
      <View style={{ flex: 1, gap: 3 }}>
        <Text
          numberOfLines={1}
          style={{
            color: colors.heading,
            fontSize: 16,
            fontWeight: "600",
            letterSpacing: -0.1,
          }}
        >
          {title}
        </Text>
        <Text numberOfLines={1} style={{ color: colors.muted, fontSize: 13 }}>
          {subtitle}
        </Text>
      </View>
      <Icon color={colors.iconMuted} name="chevron" size={20} />
    </Pressable>
  );
}
