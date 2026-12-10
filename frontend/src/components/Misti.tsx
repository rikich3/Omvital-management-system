/** Silueta del volcán Misti con el Chachani y el Pichu Pichu, dibujada a mano para OmVital. */
export function MistiMark({ size = 36 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" aria-hidden>
      <rect width="64" height="64" rx="16" fill="#f7f3ec" />
      <path d="M8 48 L26 22 L31 28 L36 20 L56 48 Z" fill="#1f5e59" />
      <path d="M32.5 24.5 L36 20 L40 26 L37.5 25 L35 27 Z" fill="#fff" />
      <circle cx="47" cy="15" r="4.5" fill="#e9b45a" />
    </svg>
  )
}

export function MistiLandscape() {
  return (
    <svg className="misti" viewBox="0 0 800 260" preserveAspectRatio="xMidYMax slice" aria-hidden>
      <path d="M0 200 C 80 170, 140 150, 210 120 L 260 135 C 300 120, 330 110, 370 70 L 395 52 L 420 60 L 445 50 C 520 110, 600 160, 680 170 C 730 176, 770 182, 800 190 L 800 260 L 0 260 Z" fill="rgba(255,255,255,.08)" />
      <path d="M380 62 L395 52 L420 60 L445 50 L460 66 L440 70 L425 64 L405 72 Z" fill="rgba(255,255,255,.55)" />
      <path d="M0 230 C 120 205, 260 200, 400 210 C 540 220, 660 205, 800 215 L 800 260 L 0 260 Z" fill="rgba(0,0,0,.18)" />
      <path d="M40 260 L40 236 L52 236 L52 226 L64 226 L64 236 L90 236 L90 222 L104 214 L118 222 L118 236 L150 236 L150 260 Z" fill="rgba(247,243,236,.16)" />
    </svg>
  )
}
