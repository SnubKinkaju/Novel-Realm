/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** The origin of the API, such as http://localhost:8080. */
  readonly VITE_API_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
