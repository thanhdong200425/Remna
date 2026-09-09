import type { PropsWithChildren } from "react";
import { View, type ViewStyle } from "react-native";

import { colors, radii, shadows, spacing } from "@/constants/theme";

export function Card({
  children,
  padding = spacing.medium + 2,
  gap = spacing.medium,
  style,
}: PropsWithChildren<{
  padding?: number;
  gap?: number;
  style?: ViewStyle;
}>) {
  return (
    <View
      style={{
        backgroundColor: colors.card,
        borderCurve: "continuous",
        borderRadius: radii.card,
        gap,
        padding,
        ...shadows.card,
        ...style,
      }}
    >
      {children}
    </View>
  );
}
