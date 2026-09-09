import { Text, View } from "react-native";

import { Icon } from "@/components/ui/icon";
import { colors } from "@/constants/theme";
import type { AnalysisKind } from "@/types/analysis";

export const kindTone = {
  calendar: {
    background: colors.primarySoft,
    color: colors.onPrimarySoft,
    icon: "calendar",
    label: "Event",
  },
  vocabulary: {
    background: colors.successSoft,
    color: colors.success,
    icon: "word",
    label: "Word",
  },
} as const;

export function TypeBadge({ kind }: { kind: AnalysisKind }) {
  const tone = kindTone[kind];
  return (
    <View
      style={{
        alignItems: "center",
        alignSelf: "flex-start",
        backgroundColor: tone.background,
        borderCurve: "continuous",
        borderRadius: 999,
        flexDirection: "row",
        gap: 6,
        height: 28,
        paddingHorizontal: 12,
      }}
    >
      <Icon color={tone.color} name={tone.icon} size={14} />
      <Text
        selectable
        style={{
          color: tone.color,
          fontSize: 11.5,
          fontWeight: "700",
          letterSpacing: 0.6,
          textTransform: "uppercase",
        }}
      >
        {tone.label}
      </Text>
    </View>
  );
}
