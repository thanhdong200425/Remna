import type { PropsWithChildren } from "react";
import { View } from "react-native";

import { colors, spacing } from "@/constants/theme";

export function Card({ children }: PropsWithChildren) {
  return (
    <View
      style={{
        backgroundColor: colors.card,
        borderCurve: "continuous",
        borderRadius: 22,
        boxShadow: "0 8px 24px rgba(32, 26, 50, 0.07)",
        gap: spacing.medium,
        padding: spacing.large,
      }}
    >
      {children}
    </View>
  );
}
