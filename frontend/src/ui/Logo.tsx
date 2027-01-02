/** The letters L and C fitted into each other. The same shape as public/icon.svg, but it follows the page's colours. */
export function Logo({ size = 26 }: { size?: number }) {
  return (
    <svg className="mark" viewBox="5 5 54 54" width={size} height={size} aria-hidden>
      <path d="M5 5h13v41h41v13H5z" />
      <path className="inner" d="M25 5h34v12H37v10h22v12H25z" />
    </svg>
  )
}
