import { Pressable, Text, View } from "react-native";
import { router, type Href } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import { Icon, type IconName } from "@/components/ui/icon";
import { colors, shadows } from "@/constants/theme";

export const NAV_BAR_CLEARANCE = 108;

function NavItem({
  icon,
  label,
  active,
  onPress,
}: {
  icon: IconName;
  label: string;
  active: boolean;
  onPress: () => void;
}) {
  return (
    <Pressable
      accessibilityLabel={label}
      accessibilityRole="tab"
      accessibilityState={{ selected: active }}
      onPress={onPress}
      style={({ pressed }) => ({
        alignItems: "center",
        backgroundColor: active ? colors.primarySoft : "transparent",
        borderCurve: "continuous",
        borderRadius: 999,
        flex: 1,
        flexDirection: "row",
        gap: 8,
        height: 52,
        justifyContent: "center",
        opacity: pressed ? 0.8 : 1,
      })}
    >
      <Icon
        color={active ? colors.onPrimarySoft : colors.muted}
        name={icon}
        size={23}
      />
      <Text
        style={{
          color: active ? colors.onPrimarySoft : colors.muted,
          fontSize: 13.5,
          fontWeight: "600",
        }}
      >
        {label}
      </Text>
    </Pressable>
  );
}

/**
 * Floats over the content rather than sitting under a divider, so screens pad
 * their scroll content by `NAV_BAR_CLEARANCE` instead of shrinking.
 */
export function FloatingNavBar({
  active,
  onScan,
}: {
  active: "home" | "library";
  onScan: () => void;
}) {
  const insets = useSafeAreaInsets();

  return (
    <View
      pointerEvents="box-none"
      style={{
        bottom: 0,
        left: 0,
        paddingBottom: Math.max(insets.bottom, 16) + 4,
        paddingHorizontal: 16,
        position: "absolute",
        right: 0,
      }}
    >
      <View
        style={{
          alignItems: "center",
          backgroundColor: colors.card,
          borderCurve: "continuous",
          borderRadius: 999,
          flexDirection: "row",
          height: 68,
          paddingHorizontal: 8,
          ...shadows.floating,
        }}
      >
        <NavItem
          active={active === "home"}
          icon="home"
          label="Home"
          onPress={() => router.replace("/" as Href)}
        />
        <Pressable
          accessibilityLabel="Choose a screenshot"
          accessibilityRole="button"
          onPress={onScan}
          style={({ pressed }) => ({
            alignItems: "center",
            backgroundColor: colors.primary,
            borderCurve: "continuous",
            borderRadius: 999,
            height: 56,
            justifyContent: "center",
            opacity: pressed ? 0.85 : 1,
            width: 56,
            ...shadows.fab,
          })}
        >
          <Icon color="#FFFFFF" name="add" size={26} />
        </Pressable>
        <NavItem
          active={active === "library"}
          icon="library"
          label="Library"
          onPress={() => router.replace("/library" as Href)}
        />
      </View>
    </View>
  );
}
