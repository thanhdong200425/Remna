import { Text, View } from "react-native";

import { Icon, type IconName } from "@/components/ui/icon";
import { SectionLabel } from "@/components/ui/section-label";
import { colors } from "@/constants/theme";

/** An icon-led row for a saved event: one fact per line, divider between. */
export function IconRow({
  icon,
  primary,
  secondary,
  last = false,
}: {
  icon: IconName;
  primary: string | null;
  secondary?: string | null;
  last?: boolean;
}) {
  if (!primary) return null;
  return (
    <View
      style={{
        borderBottomColor: colors.divider,
        borderBottomWidth: last ? 0 : 1,
        flexDirection: "row",
        gap: 14,
        paddingVertical: 15,
      }}
    >
      <View style={{ marginTop: 1 }}>
        <Icon color={colors.primary} name={icon} size={20} />
      </View>
      <View style={{ flex: 1, gap: 3 }}>
        <Text
          selectable
          style={{ color: colors.heading, fontSize: 16, lineHeight: 23 }}
        >
          {primary}
        </Text>
        {secondary ? (
          <Text selectable style={{ color: colors.muted, fontSize: 14 }}>
            {secondary}
          </Text>
        ) : null}
      </View>
    </View>
  );
}

/** A labelled block for a saved word, where the value is the thing being read. */
export function LabeledBlock({
  label,
  value,
  size = 16,
  italic = false,
}: {
  label: string;
  value: string | null;
  size?: number;
  italic?: boolean;
}) {
  if (!value) return null;
  return (
    <View style={{ gap: 6 }}>
      <SectionLabel>{label}</SectionLabel>
      <Text
        selectable
        style={{
          color: italic ? colors.body : colors.heading,
          fontSize: size,
          fontStyle: italic ? "italic" : "normal",
          lineHeight: size + 8,
        }}
      >
        {value}
      </Text>
    </View>
  );
}
