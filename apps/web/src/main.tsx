import '@/styles/index.css'
import { startApp } from '@/app/bootstrap/start-app'
import { InvariantError } from '@/lib/errors/invariant-error'

const container = document.getElementById('root')

if (container === null) throw new InvariantError('index.html holds no #root element')

startApp(container)
