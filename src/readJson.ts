// Reads a server reply as JSON. If the server sent something else (for example a hosting error page),
// this throws a readable message instead of the browser's "Unexpected token ... is not valid JSON".
export async function readJson<T>(response: Response): Promise<T> {
  const text = await response.text()
  try {
    return JSON.parse(text) as T
  } catch {
    throw new Error(
      response.status === 404
        ? 'This part of the app is not available on this server (404).'
        : `The server sent an unexpected reply (status ${response.status}). Please try again.`,
    )
  }
}
