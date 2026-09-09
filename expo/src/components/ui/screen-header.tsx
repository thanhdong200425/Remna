import { Text, View } from "react-native";
import { router } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import { IconButton } from "@/components/ui/icon-button";
import type { IconName } from "@/components/ui/icon";
import { colors } from "@/constants/theme";

export type HeaderAction = {
  icon: IconName;
  label: string;
  onPress: () => void;
};

/**
 * Circular chips on the left and right, title centred underneath. The right
 * slot keeps its width when empty so the title stays optically centred.
 */
export function ScreenHeader({
  title,
  leading = "back",
  onLeadingPress,
  action = null,
}: {
  title?: string;
  leading?: "back" | "close" | null;
  onLeadingPress?: () => void;
  action?: HeaderAction | null;
}) {
  const insets = useSafeAreaInsets();
  const goBack = () => {
    if (onLeadingPress) {
      onLeadingPress();
      return;
    }
    if (router.canGoBack()) router.back();
    else router.replace("/");
  };

  return (
    <View style={{ paddingTop: insets.top }}>
      <View
        style={{
          alignItems: "center",
          flexDirection: "row",
          height: 52,
          justifyContent: "space-between",
          paddingHorizontal: 16,
        }}
      >
        {leading ? (
          <IconButton
            icon={leading}
            label={leading === "close" ? "Close" : "Go back"}
            onPress={goBack}
          />
        ) : (
          <View style={{ height: 44, width: 44 }} />
        )}
        {action ? (
          <IconButton
            icon={action.icon}
            label={action.label}
            onPress={action.onPress}
          />
        ) : (
          <View style={{ height: 44, width: 44 }} />
        )}
      </View>
      {title ? (
        <Text
          selectable
          style={{
            color: colors.heading,
            fontSize: 19,
            fontWeight: "600",
            letterSpacing: -0.2,
            paddingBottom: 10,
            paddingHorizontal: 24,
            paddingTop: 4,
            textAlign: "center",
          }}
        >
          {title}
        </Text>
      ) : null}
    </View>
  );
}
