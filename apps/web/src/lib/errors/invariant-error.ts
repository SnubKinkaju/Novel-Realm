/** A state the code rules out has happened: a programming error, never a case to show the user. */
export class InvariantError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'InvariantError'
  }
}
