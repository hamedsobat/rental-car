import { useId } from "react";
import type { CarType } from "./api";

export default function CarIllustration({
  type = "SEDAN",
  hero = false,
}: {
  type?: CarType;
  hero?: boolean;
}) {
  const uid = useId().replaceAll(":", "");
  const tall = type !== "SEDAN";
  const van = type === "VAN";
  const base = type === "SUV" ? "#b7c3b9" : van ? "#d4b8a2" : "#e5e7df";
  return (
    <svg
      viewBox="0 0 540 250"
      className={`car-art ${hero ? "hero-car" : ""}`}
      role="img"
      aria-label={`${type.toLowerCase()} illustration`}
    >
      <defs>
        <linearGradient id={`${uid}-body`} x1="0" y1="0" x2="0.4" y2="1">
          <stop stopColor="#fff" />
          <stop offset=".35" stopColor={base} />
          <stop offset="1" stopColor={van ? "#a48673" : "#788881"} />
        </linearGradient>
        <linearGradient id={`${uid}-glass`} x2="1" y2="1">
          <stop stopColor="#75928d" />
          <stop offset=".5" stopColor="#263d3d" />
          <stop offset="1" stopColor="#122a2a" />
        </linearGradient>
        <radialGradient id={`${uid}-wheel`}>
          <stop stopColor="#78827f" />
          <stop offset=".3" stopColor="#b6c0b9" />
          <stop offset=".4" stopColor="#36423e" />
          <stop offset=".7" stopColor="#141e1b" />
          <stop offset="1" stopColor="#0d1513" />
        </radialGradient>
        <filter id={`${uid}-shadow`}>
          <feGaussianBlur stdDeviation="9" />
        </filter>
      </defs>
      <ellipse
        cx="285"
        cy="207"
        rx="210"
        ry="13"
        fill="#132c26"
        opacity=".17"
        filter={`url(#${uid}-shadow)`}
      />
      <g transform={hero ? "translate(-8 -4) rotate(-4 270 140)" : undefined}>
        <path
          d={
            van
              ? "M63 139 L89 91 Q101 69 143 65 L356 65 Q389 67 411 100 L445 129 L487 147 L492 181 Q487 194 467 195 L77 195 Q53 185 63 139Z"
              : tall
                ? "M59 148 L110 125 L154 76 Q169 65 204 65 L332 67 Q357 70 385 105 L416 129 L479 145 Q492 153 494 178 L485 192 L73 193 Q51 187 59 148Z"
                : "M53 152 L118 133 L170 91 Q185 80 216 79 L321 83 Q347 86 378 114 L411 135 L476 148 Q490 152 495 173 L484 191 L68 191 Q49 183 53 152Z"
          }
          fill={`url(#${uid}-body)`}
          stroke="#687b71"
          strokeWidth="1.5"
        />
        <path
          d={
            van
              ? "M115 91 Q122 79 148 78 L351 78 Q370 80 389 111 L398 122 L101 122Z"
              : tall
                ? "M143 124 L173 83 Q182 77 207 77 L327 80 Q347 82 377 119 L383 124Z"
                : "M148 131 L183 99 Q194 91 218 91 L316 94 Q336 96 365 123 L376 131Z"
          }
          fill={`url(#${uid}-glass)`}
          stroke="#526a60"
          strokeWidth="3"
        />
        <path
          d={
            van
              ? "M214 78 L213 123 M308 78 L313 123"
              : tall
                ? "M244 77 L244 124 M326 81 L339 124"
                : "M252 92 L253 131 M315 95 L330 130"
          }
          stroke="#b6bfb7"
          strokeWidth="6"
        />
        <path
          d="M89 153 Q276 164 464 151 M102 181 L453 181"
          fill="none"
          stroke="#f5f7ed"
          strokeWidth="2"
          opacity=".65"
        />
        <path
          d="M251 139 L252 178 M366 140 L375 178"
          stroke="#65796f"
          fill="none"
          opacity=".6"
        />
        <rect x="270" y="141" width="19" height="4" rx="2" fill="#687b73" />
        <rect x="375" y="142" width="17" height="4" rx="2" fill="#687b73" />
        <path d="M65 153 L102 146 L101 156 L65 164Z" fill="#ecb5a2" />
        <path
          d="M456 151 L482 158 L487 168 L452 162Z"
          fill="#f2f4d8"
          stroke="#a4b8a8"
        />
        <path d="M458 175 L490 174 L481 185 L456 185Z" fill="#233c33" />
        <path d="M63 177 L80 177" stroke="#253d32" strokeWidth="5" />
        <g>
          <circle cx="145" cy="183" r="34" fill="#18251f" />
          <circle cx="145" cy="183" r="28" fill={`url(#${uid}-wheel)`} />
          <circle cx="145" cy="183" r="19" fill="#98a49a" />
          <path
            d="M145 165V201 M127 183H163 M132 170L158 196 M132 196L158 170"
            stroke="#35483d"
            strokeWidth="5"
          />
          <circle cx="145" cy="183" r="7" fill="#c5cbc0" />
        </g>
        <g>
          <circle cx="418" cy="183" r="34" fill="#18251f" />
          <circle cx="418" cy="183" r="28" fill={`url(#${uid}-wheel)`} />
          <circle cx="418" cy="183" r="19" fill="#98a49a" />
          <path
            d="M418 165V201 M400 183H436 M405 170L431 196 M405 196L431 170"
            stroke="#35483d"
            strokeWidth="5"
          />
          <circle cx="418" cy="183" r="7" fill="#c5cbc0" />
        </g>
        <path
          d="M365 119 L382 119 Q390 122 384 129 L369 128Z"
          fill={base}
          stroke="#6b7b71"
        />
      </g>
    </svg>
  );
}
