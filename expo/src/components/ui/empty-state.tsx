import { Text, View } from "react-native";

import { Icon } from "@/components/ui/icon";
import { colors } from "@/constants/theme";

/** Built from plain views so the app needs no vector illustration pipeline. */
function LibraryArt() {
  return (
    <View
      style={{
        alignItems: "center",
        height: 150,
        justifyContent: "center",
        width: 176,
      }}
    >
      <View
        style={{
          backgroundColor: colors.primarySoft,
          borderColor: colors.outline,
          borderCurve: "continuous",
          borderRadius: 12,
          borderWidth: 2,
          height: 104,
          left: 26,
          position: "absolute",
          transform: [{ rotate: "-9deg" }],
          width: 82,
        }}
      />
      <View
        style={{
          backgroundColor: colors.card,
          borderColor: colors.outline,
          borderCurve: "continuous",
          borderRadius: 12,
          borderWidth: 2,
          gap: 9,
          height: 108,
          justifyContent: "center",
          left: 66,
          paddingHorizontal: 14,
          position: "absolute",
          transform: [{ rotate: "7deg" }],
          width: 86,
        }}
      >
        <View
          style={{
            backgroundColor: colors.outline,
            borderRadius: 999,
            height: 4,
          }}
        />
        <View
          style={{
            backgroundColor: colors.outline,
            borderRadius: 999,
            height: 4,
          }}
        />
        <View
          style={{
            backgroundColor: colors.outline,
            borderRadius: 999,
            height: 4,
            width: "62%",
          }}
        />
      </View>
      <View style={{ left: 22, position: "absolute", top: 96 }}>
        <Icon color={colors.primary} name="sparkle" size={22} />
      </View>
      <View style={{ position: "absolute", right: 8, top: 12 }}>
        <Icon color={colors.primary} name="sparkle" size={28} />
      </View>
    </View>
  );
}

function UnsupportedArt() {
  return (
    <View
      style={{
        alignItems: "center",
        height: 150,
        justifyContent: "center",
        width: 176,
      }}
    >
      <View
        style={{
          borderColor: colors.outline,
          borderCurve: "continuous",
          borderRadius: 12,
          borderStyle: "dashed",
          borderWidth: 2,
          gap: 10,
          height: 108,
          justifyContent: "center",
          paddingHorizontal: 16,
          width: 86,
        }}
      >
        <View
          style={{
            backgroundColor: colors.divider,
            borderRadius: 999,
            height: 4,
          }}
        />
        <View
          style={{
            backgroundColor: colors.divider,
            borderRadius: 999,
            height: 4,
          }}
        />
        <View
          style={{
            backgroundColor: colors.divider,
            borderRadius: 999,
            height: 4,
            width: "60%",
          }}
        />
      </View>
      <View
        style={{
          alignItems: "center",
          backgroundColor: colors.errorSoft,
          borderColor: colors.error,
          borderRadius: 999,
          borderWidth: 2,
          bottom: 12,
          height: 44,
          justifyContent: "center",
          position: "absolute",
          right: 18,
          width: 44,
        }}
      >
        <Icon color={colors.error} name="alert" size={24} />
      </View>
    </View>
  );
}

export function EmptyState({
  art,
  title,
  body,
}: {
  art: "library" | "unsupported";
  title: string;
  body: string;
}) {
  return (
    <View style={{ alignItems: "center", gap: 18, paddingHorizontal: 12 }}>
      {art === "library" ? <LibraryArt /> : <UnsupportedArt />}
      <Text
        selectable
        style={{
          color: colors.heading,
          fontSize: 22,
          fontWeight: "700",
          letterSpacing: -0.3,
          textAlign: "center",
        }}
      >
        {title}
      </Text>
      <Text
        selectable
        style={{
          color: colors.muted,
          fontSize: 15,
          lineHeight: 22,
          textAlign: "center",
        }}
      >
        {body}
      </Text>
    </View>
  );
}
