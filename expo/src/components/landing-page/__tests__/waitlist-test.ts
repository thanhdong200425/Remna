import { isValidWaitlistEmail } from "@/components/landing-page/waitlist";

describe("isValidWaitlistEmail", () => {
  it("accepts a normal email address", () => {
    expect(isValidWaitlistEmail(" hello@example.com ")).toBe(true);
  });

  it.each(["", "hello", "hello@", "hello@example", "hello @example.com"])(
    "rejects %p",
    (email) => {
      expect(isValidWaitlistEmail(email)).toBe(false);
    },
  );
});
