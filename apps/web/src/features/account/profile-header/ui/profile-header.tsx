import type { UserResponse } from '@/lib/api/schema'
import { cn } from '@/lib/styling/class-names'
import { useProfileImages } from '../hooks/use-profile-images'
import { AvatarEditor } from './avatar-editor'
import { ProfileBanner } from './profile-banner'
import { ProfileIdentity } from './profile-identity'
import { StatsStrip } from './stats-strip'

/** The head of the profile: the banner and the avatar the reader can change, the identity, the bio and the statistics. */
export function ProfileHeader({ user }: Readonly<{ user: UserResponse }>) {
  const images = useProfileImages()
  const hasBio = user.bio !== null && user.bio !== ''

  return (
    <section className='overflow-hidden rounded-2xl border border-border bg-card'>
      <ProfileBanner bannerUrl={user.bannerUrl} images={images} />

      <div className='px-5 pb-5 sm:px-7 sm:pb-6'>
        <div className='-mt-12'>
          <AvatarEditor user={user} images={images} />
          <ProfileIdentity user={user} />
        </div>

        <p className={cn('mt-3 max-w-2xl text-sm leading-relaxed', hasBio ? 'text-foreground/90' : 'italic text-muted-foreground')}>
          {user.bio ?? "Aucune bio pour le moment — racontez-vous dans l'onglet Profil."}
        </p>

        {images.problem !== null && (
          <p role='alert' className='mt-3 text-sm text-destructive'>
            {images.problem}
          </p>
        )}

        <div className='mt-5 border-t border-border pt-5'>
          <StatsStrip />
        </div>
      </div>
    </section>
  )
}
