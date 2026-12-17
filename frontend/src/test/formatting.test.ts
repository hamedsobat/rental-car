import { expect, it } from "vitest";
import { money } from "../api";

it("preserves fractional currency instead of rounding it to whole PLN", () => {
  expect(money(180.25)).toBe("180.25");
  expect(money(540.3)).toBe("540.30");
});

it("keeps whole-price labels clean while grouping large totals", () => {
  expect(money(180)).toBe("180");
  expect(money(1080)).toBe("1,080");
});
