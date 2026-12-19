// @vitest-environment jsdom
import { afterEach, describe, expect, test, vi } from 'vitest';
import type { ChatMessage, ChatMessageChunk } from '@mui/x-chat/headless';
import { createChatbotAdapter } from './chatbotAdapter';

const settings = { requestToken: 'token', openAIKey: 'sk-test', model: 'gpt-test', teamId: 42 }

function sseResponse(body: string, status = 200): Response {
	const bytes = new TextEncoder().encode(body)
	// Splits the body into small pieces, so events cross chunk boundaries
	const stream = new ReadableStream<Uint8Array>({
		start(controller) {
			for (let i = 0; i < bytes.length; i += 7) controller.enqueue(bytes.slice(i, i + 7))
			controller.close()
		}
	})
	return new Response(stream, { status, headers: { 'Content-Type': 'text/event-stream' } })
}

async function readAll(stream: ReadableStream<ChatMessageChunk | unknown>): Promise<unknown[]> {
	const chunks: unknown[] = []
	const reader = stream.getReader()
	for (;;) {
		const { done, value } = await reader.read()
		if (done) return chunks
		chunks.push(value)
	}
}

const userMessage: ChatMessage = { id: 'u2', role: 'user', parts: [{ type: 'text', text: 'How are my players?' }] }
const history: ChatMessage[] = [
	{ id: 'u1', role: 'user', parts: [{ type: 'text', text: 'Hi' }] },
	{ id: 'a1', role: 'assistant', parts: [{ type: 'text', text: 'Hello!' }] },
]

afterEach(() => vi.unstubAllGlobals())

describe('chatbotAdapter', () => {
	test('sends the history and maps the events to chunks', async () => {
		const fetchMock = vi.fn().mockResolvedValue(sseResponse(
			'event: status\ndata: {"tool":"get_players","message":"Looking up your players"}\n\n' +
			'event: ping\ndata: {}\n\n' +
			'event: delta\ndata: {"text":"Your "}\n\n' +
			'event: delta\ndata: {"text":"players"}\n\n' +
			'event: done\ndata: {"responseId":"resp_1"}\n\n'))
		vi.stubGlobal('fetch', fetchMock)

		const adapter = createChatbotAdapter(() => settings)
		const stream = await adapter.sendMessage({ message: userMessage, messages: history, signal: new AbortController().signal })
		const chunks = await readAll(stream) as { type: string, [k: string]: unknown }[]

		const [url, init] = fetchMock.mock.calls[0]
		expect(url).toContain('/api/chatbot/ask?teamId=42')
		expect(init.headers).toMatchObject({ Authorization: 'Bearer token', 'OpenAI-Key': 'sk-test' })
		expect(JSON.parse(init.body)).toEqual({
			model: 'gpt-test',
			messages: [
				{ role: 'user', content: 'Hi' },
				{ role: 'assistant', content: 'Hello!' },
				{ role: 'user', content: 'How are my players?' },
			]
		})

		expect(chunks.map(c => c.type)).toEqual(['start', 'tool-input-start', 'tool-input-available',
			'tool-output-available', 'text-start', 'text-delta', 'text-delta', 'text-end', 'finish'])
		expect(chunks[1]).toMatchObject({ toolName: 'get_players', dynamic: true })
		expect(chunks.filter(c => c.type === 'text-delta').map(c => c.delta).join('')).toBe('Your players')
	})

	test('fails the send on an HTTP error before the stream', async () => {
		vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('Incorrect API key', { status: 401 })))
		const adapter = createChatbotAdapter(() => settings)
		await expect(adapter.sendMessage({ message: userMessage, messages: [], signal: new AbortController().signal }))
			.rejects.toThrow('OpenAI rejected the API key')
	})

	test('fails the stream on an error event', async () => {
		vi.stubGlobal('fetch', vi.fn().mockResolvedValue(sseResponse(
			'event: delta\ndata: {"text":"Partial"}\n\n' +
			'event: error\ndata: {"status":504,"message":"OpenAI did not respond in time"}\n\n')))
		const adapter = createChatbotAdapter(() => settings)
		const stream = await adapter.sendMessage({ message: userMessage, messages: [], signal: new AbortController().signal })
		await expect(readAll(stream)).rejects.toThrow("OpenAI didn't respond in time")
	})

	test('fails the stream when the connection closes without done', async () => {
		vi.stubGlobal('fetch', vi.fn().mockResolvedValue(sseResponse('event: delta\ndata: {"text":"Partial"}\n\n')))
		const adapter = createChatbotAdapter(() => settings)
		const stream = await adapter.sendMessage({ message: userMessage, messages: [], signal: new AbortController().signal })
		await expect(readAll(stream)).rejects.toThrow('The answer was interrupted')
	})
})
