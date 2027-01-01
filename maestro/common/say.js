// Posts SAY as the crew's other member, straight to the local backend, while the app is open.
const id = 'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replace(/x/g, () => Math.floor(Math.random() * 16).toString(16))
const answer = http.post(CHAT_URL, {
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + CHAT_TOKEN },
    body: JSON.stringify({ body: SAY, clientId: id }),
})
if (!answer.ok) throw new Error('not said: ' + answer.status)
