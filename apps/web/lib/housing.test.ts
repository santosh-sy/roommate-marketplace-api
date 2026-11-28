import { describe, expect, it } from "vitest";

import { errorMessage, label, money } from "./housing";

describe("housing helpers", () => {
  it("formats currency and handles missing values", () => {
    expect(money(1800)).toBe("$1,800.00");
    expect(money(null)).toBe("—");
  });

  it("turns enum values into readable labels", () => {
    expect(label("PARTIALLY_PAID")).toBe("Partially paid");
    expect(label("HEATING_COOLING")).toBe("Heating cooling");
  });

  it("falls back to a generic message for non-errors", () => {
    expect(errorMessage(new Error("Boom"))).toBe("Boom");
    expect(errorMessage("x")).toBe("The request could not be completed.");
  });
});
