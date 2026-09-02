import type { ReactNode } from "react";
import { ActivityIndicator, Pressable, Text } from "react-native";

import { colors } from "@/constants/theme";

export function PrimaryButton({
  children,
  onPress,
  disabled = false,
  loading = false,
  tone = "primary",
}: {
  children: ReactNode;
  onPress: () => void;
  disabled?: boolean;
  loading?: boolean;
  tone?: "primary" | "secondary" | "danger";
}) {
  const backgroundColor =
    tone === "primary"
      ? colors.primary
      : tone === "danger"
        ? colors.errorSoft
        : colors.primarySoft;
  const textColor =
    tone === "primary"
      ? "#FFFFFF"
      : tone === "danger"
        ? colors.error
        : colors.primary;

  return (
    <Pressable
      accessibilityRole="button"
      disabled={disabled || loading}
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        backgroundColor,
        borderCurve: "continuous",
        borderRadius: 16,
        minHeight: 52,
        justifyContent: "center",
        opacity: disabled || loading ? 0.5 : pressed ? 0.8 : 1,
        paddingHorizontal: 18,
      })}
    >
      {loading ? (
        <ActivityIndicator color={textColor} />
      ) : (
        <Text
          selectable
          style={{ color: textColor, fontSize: 16, fontWeight: "700" }}
        >
          {children}
        </Text>
      )}
    </Pressable>
  );
}
