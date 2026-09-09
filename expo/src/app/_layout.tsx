import { useEffect } from "react";
import { router, usePathname, type Href } from "expo-router";
import { Stack } from "expo-router/stack";
import { useIncomingShare } from "expo-sharing";
import { StatusBar } from "expo-status-bar";
import { SafeAreaProvider } from "react-native-safe-area-context";

import { AnalysisFlowProvider } from "@/components/analysis-flow-provider";
import { colors } from "@/constants/theme";

function IncomingShareRedirect() {
  const incoming = useIncomingShare();
  const pathname = usePathname();

  useEffect(() => {
    if (incoming.sharedPayloads.length > 0 && pathname !== "/handle-share") {
      router.replace("/handle-share" as Href);
    }
  }, [incoming.sharedPayloads.length, pathname]);

  return null;
}

export default function RootLayout() {
  return (
    <SafeAreaProvider>
      <AnalysisFlowProvider>
        <IncomingShareRedirect />
        {/* Every screen draws its own header, so the native one stays hidden. */}
        <Stack
          screenOptions={{
            contentStyle: { backgroundColor: colors.background },
            headerShown: false,
          }}
        />
        <StatusBar style="dark" />
      </AnalysisFlowProvider>
    </SafeAreaProvider>
  );
}
