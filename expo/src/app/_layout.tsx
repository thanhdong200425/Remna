import { useEffect } from "react";
import { router, usePathname, type Href } from "expo-router";
import { Stack } from "expo-router/stack";
import { useIncomingShare } from "expo-sharing";
import { StatusBar } from "expo-status-bar";

import { CalendarFlowProvider } from "@/components/calendar-flow-provider";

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
    <CalendarFlowProvider>
      <IncomingShareRedirect />
      <Stack>
        <Stack.Screen
          name="index"
          options={{
            headerShown: process.env.EXPO_OS !== "web",
            title: "Remna",
          }}
        />
        <Stack.Screen name="preview" options={{ title: "Preview" }} />
        <Stack.Screen name="draft" options={{ title: "Calendar draft" }} />
        <Stack.Screen
          name="handle-share"
          options={{ headerShown: false, title: "Import screenshot" }}
        />
        <Stack.Screen name="item/[id]" options={{ title: "Saved event" }} />
      </Stack>
      <StatusBar style="auto" />
    </CalendarFlowProvider>
  );
}
