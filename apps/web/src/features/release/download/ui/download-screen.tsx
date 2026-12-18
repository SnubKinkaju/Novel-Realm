import { DownloadPanel } from './download-panel'

export function DownloadScreen() {
  return (
    <section className='mx-auto flex max-w-3xl flex-col gap-6 px-6 py-16'>
      <h1 className='font-heading text-4xl font-bold tracking-tight'>Novel Realm sur Android</h1>
      <p className='text-lg text-muted-foreground'>
        Lis tes web novels depuis leurs sites, garde ta bibliothèque sur ton téléphone et partage tes lectures avec la communauté.
      </p>
      <DownloadPanel />
      <p className='text-sm text-muted-foreground'>
        L'app s'installe hors du Play Store : à l'ouverture de l'APK, Android demande d'autoriser l'installation depuis ton navigateur.
      </p>
    </section>
  )
}
