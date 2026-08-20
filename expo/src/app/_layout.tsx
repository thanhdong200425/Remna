import { Stack } from "expo-router/stack";
import { StatusBar } from "expo-status-bar";

export default function RootLayout() {
  return (
    <>
      <Stack>
        <Stack.Screen
          name="index"
          options={{
            headerShown: process.env.EXPO_OS !== "web",
            title: "Remna",
          }}
        />
      </Stack>
      <StatusBar style="auto" />
    </>
  );
}
