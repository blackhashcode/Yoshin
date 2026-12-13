/**
 * Chart colours from the design tokens (--color-chart-* in tokens.css). Recharts draws SVG and needs
 * real colour values, so they are read from the page's CSS once. The fallbacks match tokens.css and
 * are used where no stylesheet is loaded (unit tests).
 */
const FALLBACK = {
  series: ['#0f766e', '#4b5563'],
  grid: '#e5e7eb',
  axis: '#4b5563',
}

export type ChartColors = typeof FALLBACK

let cached: ChartColors | undefined

export function chartColors(): ChartColors {
  if (cached) return cached
  const style = getComputedStyle(document.documentElement)
  const read = (name: string, fallback: string) => style.getPropertyValue(name).trim() || fallback
  const colors = {
    series: [
      read('--color-chart-1', FALLBACK.series[0] ?? ''),
      read('--color-chart-2', FALLBACK.series[1] ?? ''),
    ],
    grid: read('--color-chart-grid', FALLBACK.grid),
    axis: read('--color-chart-axis', FALLBACK.axis),
  }
  // Cache only real stylesheet values, so a call before the CSS loads is not remembered.
  if (style.getPropertyValue('--color-chart-1').trim()) cached = colors
  return colors
}
