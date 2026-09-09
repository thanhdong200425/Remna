import { Text } from "react-native";

import { colors } from "@/constants/theme";

export function SectionLabel({ children }: { children: string }) {
  return (
    <Text
      selectable
      style={{
        color: colors.muted,
        fontSize: 11.5,
        fontWeight: "700",
        letterSpacing: 1,
        textTransform: "uppercase",
      }}
    >
      {children}
    </Text>
  );
}
