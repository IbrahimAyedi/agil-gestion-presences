export function BrandLogo({ variant = 'dark' }: { variant?: 'dark' | 'light' | 'icon' }) {
  const icon = variant === 'icon'
  return <img className={icon ? 'brand-logo brand-icon' : 'brand-logo'}
    src={icon ? '/brand/icon.svg' : '/brand/logo-' + variant + '.svg'}
    alt={icon ? '' : 'CampusPrésence'} width={icon ? 64 : 356} height={64} />
}
