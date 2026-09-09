import type { ReactNode } from "react";
import { ActivityIndicator, Pressable, Text, View } from "react-native";

import { colors, controlHeight, spacing } from "@/constants/theme";

export type ButtonVariant = "filled" | "tonal" | "outlined" | "danger";

const TONE: Record<
  ButtonVariant,
  { background: string; border: string; label: string }
> = {
  filled: {
    background: colors.primary,
    border: "transparent",
    label: "#FFFFFF",
  },
  tonal: {
    background: colors.primarySoft,
    border: "transparent",
    label: colors.onPrimarySoft,
  },
  outlined: {
    background: "transparent",
    border: colors.outline,
    label: colors.body,
  },
  danger: {
    background: "transparent",
    border: colors.outline,
    label: colors.error,
  },
};

/** A full-round capsule. Label only — icons live in the header and in rows. */
export function Button({
  label,
  onPress,
  variant = "filled",
  disabled = false,
  loading = false,
  flex,
  height = controlHeight.primary,
}: {
  label: string;
  onPress: () => void;
  variant?: ButtonVariant;
  disabled?: boolean;
  loading?: boolean;
  flex?: number;
  height?: number;
}) {
  const tone = TONE[variant];

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled: disabled || loading }}
      disabled={disabled || loading}
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        backgroundColor: tone.background,
        borderColor: tone.border,
        borderCurve: "continuous",
        borderRadius: 999,
        borderWidth: tone.border === "transparent" ? 0 : 1,
        flexGrow: flex,
        flexShrink: flex === undefined ? undefined : 1,
        flexBasis: flex === undefined ? undefined : 0,
        height,
        justifyContent: "center",
        opacity: disabled || loading ? 0.5 : pressed ? 0.85 : 1,
        paddingHorizontal: 22,
      })}
    >
      {loading ? (
        <ActivityIndicator color={tone.label} />
      ) : (
        <Text
          numberOfLines={1}
          style={{
            color: tone.label,
            fontSize: 15.5,
            fontWeight: "600",
            letterSpacing: 0.1,
          }}
        >
          {label}
        </Text>
      )}
    </Pressable>
  );
}

/** Abandon on the left, proceed on the right, in one row. */
export function ActionRow({ children }: { children: ReactNode }) {
  return (
    <View style={{ flexDirection: "row", gap: spacing.small + 2 }}>
      {children}
    </View>
  );
}

/** A low-emphasis action that reads as a link rather than a control. */
export function TextButton({
  label,
  onPress,
  tone = "primary",
  disabled = false,
}: {
  label: string;
  onPress: () => void;
  tone?: "primary" | "danger" | "muted";
  disabled?: boolean;
}) {
  const color =
    tone === "danger"
      ? colors.error
      : tone === "muted"
        ? colors.body
        : colors.primaryInk;

  return (
    <Pressable
      accessibilityRole="button"
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        height: 44,
        justifyContent: "center",
        opacity: disabled ? 0.5 : pressed ? 0.7 : 1,
      })}
    >
      <Text style={{ color, fontSize: 14, fontWeight: "600" }}>{label}</Text>
    </Pressable>
  );
}
