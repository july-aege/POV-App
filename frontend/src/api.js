// Kleine Hilfen für die Anfragen an das Backend. Fehler kommen als {"fehler": "..."}.
async function auswerten(antwort) {
  const text = await antwort.text()
  let daten = {}
  try { daten = text ? JSON.parse(text) : {} } catch { daten = { fehler: text } }
  if (!antwort.ok) throw new Error(daten.fehler || `Fehler ${antwort.status}`)
  return daten
}

export async function getJson(pfad) {
  return auswerten(await fetch(pfad))
}

export async function postJson(pfad, daten) {
  return auswerten(await fetch(pfad, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(daten ?? {})
  }))
}

export async function postForm(pfad, formData) {
  return auswerten(await fetch(pfad, { method: 'POST', body: formData }))
}
