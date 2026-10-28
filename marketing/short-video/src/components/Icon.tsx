import React from "react";

// Line icons. The paths come from landing/public/landing/*.svg (calendar, clock, pin, check).
const ICONS = {
  calendar: {
    viewBox: "0 0 14 14",
    paths: [
      "M10.5 2.91667H3.5C2.69458 2.91667 2.04167 3.56958 2.04167 4.375V10.2083C2.04167 11.0137 2.69458 11.6667 3.5 11.6667H10.5C11.3054 11.6667 11.9583 11.0137 11.9583 10.2083V4.375C11.9583 3.56958 11.3054 2.91667 10.5 2.91667Z",
      "M2.04167 5.54167H11.9583M4.66667 2.04167V3.79167M9.33333 2.04167V3.79167",
    ],
  },
  clock: {
    viewBox: "0 0 15.04 15.04",
    paths: [
      "M7.52 12.8467C10.4618 12.8467 12.8467 10.4618 12.8467 7.51999C12.8467 4.57815 10.4618 2.19332 7.52 2.19332C4.57816 2.19332 2.19333 4.57815 2.19333 7.51999C2.19333 10.4618 4.57816 12.8467 7.52 12.8467Z",
      "M7.52 4.69999V7.51999L9.4 8.77333",
    ],
  },
  pin: {
    viewBox: "0 0 15.04 15.04",
    paths: [
      "M7.52 13.16C10.0267 10.34 11.5933 8.33467 11.5933 6.58001C11.5933 5.49969 11.1642 4.46362 10.4003 3.69973C9.63638 2.93583 8.60032 2.50668 7.52 2.50668C6.43969 2.50668 5.40362 2.93583 4.63972 3.69973C3.87582 4.46362 3.44667 5.49969 3.44667 6.58001C3.44667 8.33467 5.01334 10.34 7.52 13.16Z",
      "M7.52 7.896C8.31603 7.896 8.96133 7.25069 8.96133 6.45467C8.96133 5.65864 8.31603 5.01333 7.52 5.01333C6.72397 5.01333 6.07867 5.65864 6.07867 6.45467C6.07867 7.25069 6.72397 7.896 7.52 7.896Z",
    ],
  },
  check: {
    viewBox: "0 0 13.16 13.16",
    paths: ["M2.74166 6.85417L5.20916 9.32167L10.4183 3.83834"],
  },
} as const;

export type IconName = keyof typeof ICONS;

export const Icon: React.FC<{
  name: IconName;
  size: number;
  color: string;
  strokeWidth?: number;
}> = ({name, size, color, strokeWidth = 1.1}) => {
  const icon = ICONS[name];
  return (
    <svg
      width={size}
      height={size}
      viewBox={icon.viewBox}
      fill="none"
      style={{display: "block", flex: "0 0 auto"}}
    >
      {icon.paths.map((d) => (
        <path
          key={d}
          d={d}
          stroke={color}
          strokeWidth={strokeWidth}
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      ))}
    </svg>
  );
};
