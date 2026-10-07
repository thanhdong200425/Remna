import {
  isValidWaitlistEmail,
  submitWaitlistEmail,
  waitlistVariantFrom,
} from "../waitlist";

const endpoint = "https://script.example.com/exec";

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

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

  it.each(["=sum(a1)@example.com", "+hello@example.com", "-hello@example.com"])(
    "rejects %p because a spreadsheet reads it as a formula",
    (email) => {
      expect(isValidWaitlistEmail(email)).toBe(false);
    },
  );

  it("rejects an address longer than 254 characters", () => {
    expect(isValidWaitlistEmail(`${"a".repeat(243)}@example.com`)).toBe(false);
  });
});

describe("waitlistVariantFrom", () => {
  it.each([
    ["", "general"],
    ["?v=parents", "parents"],
    ["?utm_source=tiktok&v=parents", "parents"],
    ["?v=unknown", "general"],
    ["?v=PARENTS", "general"],
  ])("reads %p as %p", (search, variant) => {
    expect(waitlistVariantFrom(search)).toBe(variant);
  });
});

describe("submitWaitlistEmail", () => {
  it("posts the normalized email and the variant, and reports saved", async () => {
    const fetchMock = vi.fn<typeof fetch>(async () =>
      jsonResponse({ ok: true }),
    );

    const result = await submitWaitlistEmail(
      " Hello@Example.com ",
      "parents",
      endpoint,
      fetchMock,
    );

    expect(result).toBe("saved");
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(endpoint);
    expect(init?.method).toBe("POST");
    expect(init?.headers).toEqual({
      "Content-Type": "text/plain;charset=utf-8",
    });
    expect(JSON.parse(String(init?.body))).toEqual({
      email: "hello@example.com",
      variant: "parents",
    });
  });

  it("does not call the network when the endpoint is not set", async () => {
    const fetchMock = vi.fn<typeof fetch>();

    const result = await submitWaitlistEmail(
      "hello@example.com",
      "general",
      "",
      fetchMock,
    );

    expect(result).toBe("failed");
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("reports failed when the script rejects the email", async () => {
    const fetchMock = vi.fn<typeof fetch>(async () =>
      jsonResponse({ ok: false, error: "invalid" }),
    );

    expect(
      await submitWaitlistEmail(
        "hello@example.com",
        "general",
        endpoint,
        fetchMock,
      ),
    ).toBe("failed");
  });

  it("reports failed on an HTTP error", async () => {
    const fetchMock = vi.fn<typeof fetch>(async () =>
      jsonResponse({ ok: true }, 500),
    );

    expect(
      await submitWaitlistEmail(
        "hello@example.com",
        "general",
        endpoint,
        fetchMock,
      ),
    ).toBe("failed");
  });

  it("reports failed when the response is not JSON", async () => {
    const fetchMock = vi.fn<typeof fetch>(
      async () => new Response("<html>Sign in</html>"),
    );

    expect(
      await submitWaitlistEmail(
        "hello@example.com",
        "general",
        endpoint,
        fetchMock,
      ),
    ).toBe("failed");
  });

  it("reports failed when the network request throws", async () => {
    const fetchMock = vi.fn<typeof fetch>(async () => {
      throw new TypeError("Failed to fetch");
    });

    expect(
      await submitWaitlistEmail(
        "hello@example.com",
        "general",
        endpoint,
        fetchMock,
      ),
    ).toBe("failed");
  });
});
