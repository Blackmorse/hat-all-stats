import { authHeaders } from './AuthClient';

const baseUrl = import.meta.env.VITE_HATTID_SERVER_URL ?? ''

export interface ChatModel {
	id: string,
	created: number
}

export interface ChatbotMessage {
	role: 'user' | 'assistant',
	content: string
}

// Events of POST /api/chatbot/ask, see ChatEvent.scala in web-zio
export type ChatbotEvent =
	| { type: 'delta', text: string }
	| { type: 'status', tool: string, message: string }
	| { type: 'done', responseId: string }
	| { type: 'error', status: number, message: string }
	| { type: 'ping' }

// A request that failed before the answer started streaming. The body is plain (HTML-escaped) text
export class ChatbotHttpError extends Error {
	status: number
	constructor(status: number, message: string) {
		super(message)
		this.status = status
	}
}

// The OpenAI key goes in a header on every request. The backend forwards it to OpenAI and doesn't store it
function chatbotHeaders(requestToken: string, openAIKey: string) {
	return { ...authHeaders(requestToken), 'OpenAI-Key': openAIKey }
}

async function toHttpError(response: Response): Promise<ChatbotHttpError> {
	const body = await response.text().catch(() => '')
	const text = new DOMParser().parseFromString(body, 'text/html').documentElement.textContent ?? ''
	return new ChatbotHttpError(response.status, text.trim())
}

export async function getChatModels(requestToken: string, openAIKey: string, signal?: AbortSignal): Promise<ChatModel[]> {
	const response = await fetch(`${baseUrl}/api/chatbot/models`, {
		headers: chatbotHeaders(requestToken, openAIKey),
		signal
	})
	if (!response.ok) throw await toHttpError(response)
	return await response.json() as ChatModel[]
}

// Sends the whole conversation (the backend is stateless) and yields the events of the streamed answer.
// Uses fetch instead of EventSource, because EventSource can't send a POST body or headers
export async function* askChatbot(requestToken: string, openAIKey: string, teamId: number, model: string,
		messages: ChatbotMessage[], signal: AbortSignal): AsyncGenerator<ChatbotEvent> {
	const response = await fetch(`${baseUrl}/api/chatbot/ask?teamId=${encodeURIComponent(teamId)}`, {
		method: 'POST',
		headers: { ...chatbotHeaders(requestToken, openAIKey), 'Content-Type': 'application/json' },
		body: JSON.stringify({ model, messages }),
		signal
	})
	if (!response.ok || !response.body) throw await toHttpError(response)

	for await (const sse of readServerSentEvents(response.body)) {
		const data = sse.data ? JSON.parse(sse.data) : {}
		switch (sse.event) {
			case 'delta': yield { type: 'delta', text: data.text ?? '' }; break
			case 'status': yield { type: 'status', tool: data.tool ?? '', message: data.message ?? '' }; break
			case 'done': yield { type: 'done', responseId: data.responseId ?? '' }; break
			case 'error': yield { type: 'error', status: data.status ?? 500, message: data.message ?? '' }; break
			case 'ping': yield { type: 'ping' }; break
			// Unknown events are skipped, so the backend can add new ones
		}
	}
}

// A minimal parser of the text/event-stream format: "event:" and "data:" fields, events separated by an empty line
async function* readServerSentEvents(body: ReadableStream<Uint8Array>): AsyncGenerator<{ event: string, data: string }> {
	const reader = body.pipeThrough(new TextDecoderStream()).getReader()
	let buffer = ''
	let event = ''
	let data: string[] = []
	try {
		for (;;) {
			const { done, value } = await reader.read()
			if (done) break
			buffer += value
			const lines = buffer.split(/\r?\n/)
			buffer = lines.pop() ?? ''
			for (const line of lines) {
				if (line === '') {
					if (data.length > 0 || event) yield { event: event || 'message', data: data.join('\n') }
					event = ''
					data = []
				} else if (!line.startsWith(':')) {
					const colon = line.indexOf(':')
					const field = colon === -1 ? line : line.slice(0, colon)
					let value = colon === -1 ? '' : line.slice(colon + 1)
					if (value.startsWith(' ')) value = value.slice(1)
					if (field === 'event') event = value
					else if (field === 'data') data.push(value)
				}
			}
		}
	} finally {
		// Closes the connection if the consumer stopped early
		reader.cancel().catch(() => {})
	}
}
