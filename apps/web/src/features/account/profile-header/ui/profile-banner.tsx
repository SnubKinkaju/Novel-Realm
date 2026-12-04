import { Delete02Icon, ImageAdd01Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { useRef, type ReactNode } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { assetUrl } from '@/lib/media/asset-url'
import type { ProfileImages } from '../hooks/use-profile-images'
import { ImageFileInput } from './image-file-input'

interface BannerButtonProps {
  icon: IconSvgElement
  label?: string
  onClick: () => void
  disabled: boolean
  children?: ReactNode
}

function BannerButton({ icon, label, onClick, disabled, children }: Readonly<BannerButtonProps>) {
  return (
    <button
      type='button'
      onClick={onClick}
      disabled={disabled}
      aria-label={label}
      title={label}
      className='inline-flex items-center gap-1.5 rounded-full border border-foreground/15 bg-background/55 px-3 py-1.5 text-xs font-semibold text-foreground backdrop-blur transition-colors hover:bg-background/75 disabled:pointer-events-none disabled:opacity-60'
    >
      <Icon icon={icon} size={14} />
      {children}
    </button>
  )
}

function changeLabel(hasBanner: boolean, sending: boolean): string {
  if (sending) return 'Envoi…'

  return hasBanner ? 'Changer la bannière' : 'Ajouter une bannière'
}

interface ProfileBannerProps {
  bannerUrl: string | null
  images: ProfileImages
}

/** The banner across the top of the profile, or the accent gradient without one, with its change and remove buttons. */
export function ProfileBanner({ bannerUrl, images }: Readonly<ProfileBannerProps>) {
  const inputRef = useRef<HTMLInputElement>(null)
  const busy = images.busy !== null
  const hasBanner = bannerUrl !== null && bannerUrl !== ''

  return (
    <div className='relative h-40 sm:h-52'>
      <ImageFileInput
        inputRef={inputRef}
        onPick={(file) => {
          images.pick('banner', file)
        }}
      />
      {hasBanner ? (
        <img src={assetUrl(bannerUrl)} alt='' className='absolute inset-0 size-full object-cover' />
      ) : (
        <div className='absolute inset-0 bg-linear-to-br from-primary/30 via-primary/10 to-secondary' />
      )}
      <div className='absolute inset-x-0 bottom-0 h-16 bg-linear-to-t from-background/45 to-transparent' />

      <div className='absolute right-3 top-3 flex gap-2'>
        <BannerButton icon={ImageAdd01Icon} onClick={() => inputRef.current?.click()} disabled={busy}>
          {changeLabel(hasBanner, images.busy === 'banner')}
        </BannerButton>
        {hasBanner && (
          <BannerButton
            icon={Delete02Icon}
            label='Supprimer la bannière'
            onClick={() => {
              images.remove('banner')
            }}
            disabled={busy}
          />
        )}
      </div>
    </div>
  )
}
