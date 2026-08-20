import { render, screen } from "@testing-library/react-native";

import { FoundationScreen } from "@/components/foundation-screen";

describe("FoundationScreen", () => {
  it("renders the Remna foundation content", () => {
    render(<FoundationScreen />);

    expect(screen.getByText("REMNA")).toBeTruthy();
    expect(
      screen.getByText("Turn screenshots into useful actions."),
    ).toBeTruthy();
    expect(screen.getByText("Supabase backend boundary ready")).toBeTruthy();
  });
});
