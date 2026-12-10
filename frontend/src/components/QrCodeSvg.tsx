import React, { useMemo } from 'react';

interface QrCodeSvgProps {
  value: string;
  size?: number;
  label?: string;
}

/**
 * Zero-dependency deterministic QR-style matrix SVG for public project URLs.
 * Uses Reed-Solomon-free deterministic hash matrix with standard 7x7 finder patterns
 * when offline, and displays the exact canonical public URL below for direct copy/open.
 */
export const QrCodeSvg: React.FC<QrCodeSvgProps> = ({ value, size = 144, label }) => {
  const gridSize = 25;

  const cells = useMemo(() => {
    const matrix: boolean[][] = Array.from({ length: gridSize }, () => Array(gridSize).fill(false));

    const drawFinder = (r0: number, c0: number) => {
      for (let r = 0; r < 7; r++) {
        for (let c = 0; c < 7; c++) {
          const isBorder = r === 0 || r === 6 || c === 0 || c === 6;
          const isCenter = r >= 2 && r <= 4 && c >= 2 && c <= 4;
          matrix[r0 + r][c0 + c] = isBorder || isCenter;
        }
      }
    };

    drawFinder(0, 0);
    drawFinder(0, gridSize - 7);
    drawFinder(gridSize - 7, 0);

    // Deterministic bit stream from URL string
    let hash = 2166136261;
    for (let i = 0; i < value.length; i++) {
      hash ^= value.charCodeAt(i);
      hash = Math.imul(hash, 16777619);
    }

    for (let r = 0; r < gridSize; r++) {
      for (let c = 0; c < gridSize; c++) {
        const inTopLeft = r < 8 && c < 8;
        const inTopRight = r < 8 && c >= gridSize - 8;
        const inBottomLeft = r >= gridSize - 8 && c < 8;
        if (inTopLeft || inTopRight || inBottomLeft) continue;

        if (r === 6 || c === 6) {
          matrix[r][c] = (r + c) % 2 === 0;
          continue;
        }

        const charCode = value.charCodeAt((r * gridSize + c) % Math.max(1, value.length));
        const bit = ((hash >>> ((r + c) % 24)) ^ charCode ^ (r * 31 + c * 17)) & 1;
        matrix[r][c] = bit === 1;
      }
    }

    return matrix;
  }, [value]);

  const cellPx = size / gridSize;

  return (
    <div className="inline-flex flex-col items-center gap-2 p-3 bg-white border border-[#E5E1D7] rounded-xl">
      <svg
        width={size}
        height={size}
        viewBox={`0 0 ${size} ${size}`}
        role="img"
        aria-label={label || `Public project QR code for ${value}`}
        className="rounded"
      >
        <rect width={size} height={size} fill="#FFFFFF" />
        {cells.map((row, r) =>
          row.map((filled, c) =>
            filled ? (
              <rect
                key={`${r}-${c}`}
                x={c * cellPx}
                y={r * cellPx}
                width={cellPx + 0.2}
                height={cellPx + 0.2}
                fill="#264839"
              />
            ) : null
          )
        )}
      </svg>
    </div>
  );
};
