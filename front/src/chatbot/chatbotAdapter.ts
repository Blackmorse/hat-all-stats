import type { ChatAdapter, ChatMessage, ChatMessageChunk } from '@mui/x-chat/headless';
import i18n from '../i18n';
import { askChatbot, ChatbotEvent, ChatbotHttpError, ChatbotMessage } from '../rest/clients/ChatbotClient';

export interface ChatbotSettings {
	requestToken: string
	openAIKey: string
	model: string
	teamId: number
}

// The backend keeps no history, so every question sends the visible conversation as role/content pairs
function toBackendMessages(messages: ChatMessage[], message: ChatMessage): ChatbotMessage[] {
	const all = messages.some(m => m.id === message.id) ? messages : [...messages, message]
	return all
		.filter(m => m.role === 'user' || m.role === 'assistant')
		.map(m => ({
			role: m.role as 'user' | 'assistant',
			content: m.parts.map(part => part.type === 'text' ? part.text : '').join('')
		}))
		.filter(m => m.content.trim() !== '')
}

// Turns HTTP statuses (before the stream) and "error" events (during the stream) into texts for the user
export function chatbotErrorMessage(status: number, message: string): string {
	if (status === 401) return i18n.t('chatbot.error.invalid_key')
	if (status === 429) return i18n.t('chatbot.error.rate_limit')
	if (status === 413) return i18n.t('chatbot.error.too_long')
	if (status === 504) return i18n.t('chatbot.error.timeout')
	// OauthRequestTokenDoesntExist: the Hattrick session is unknown or expired
	if (status === 400 && message.includes('Request token')) return i18n.t('chatbot.error.session')
	return i18n.t('chatbot.error.generic', { message: message || `HTTP ${status}` })
}

const newId = () => crypto.randomUUID()

// Maps the backend's SSE events to MUI X Chat chunks. Tool runs ("status" events) become dynamic tool parts,
// which the page renders as translated progress lines. `getSettings` is read on each question,
// so changing the model doesn't need a new adapter
export function createChatbotAdapter(getSettings: () => ChatbotSettings): ChatAdapter {
	return {
		async sendMessage({ message, messages, signal }) {
			const settings = getSettings()
			const events = askChatbot(settings.requestToken, settings.openAIKey, settings.teamId, settings.model,
				toBackendMessages(messages, message), signal)

			// Waits for the first event, so HTTP errors (invalid key, validation) fail the send itself
			let first: IteratorResult<ChatbotEvent>
			try {
				first = await events.next()
			} catch (e) {
				if (e instanceof ChatbotHttpError) throw new Error(chatbotErrorMessage(e.status, e.message))
				throw e
			}

			const messageId = newId()
			let textId: string | null = null
			let toolCallId: string | null = null
			let finished = false

			return new ReadableStream<ChatMessageChunk>({
				async start(controller) {
					const closeText = () => {
						if (textId) controller.enqueue({ type: 'text-end', id: textId })
						textId = null
					}
					const closeTool = () => {
						if (toolCallId) controller.enqueue({ type: 'tool-output-available', toolCallId, output: {} })
						toolCallId = null
					}
					const finish = (chunk: ChatMessageChunk) => {
						closeText()
						closeTool()
						controller.enqueue(chunk)
						controller.close()
						finished = true
					}

					controller.enqueue({ type: 'start', messageId })
					try {
						let next = first
						while (!next.done && !finished) {
							const event = next.value
							switch (event.type) {
								case 'delta':
									closeTool()
									if (!textId) {
										textId = newId()
										controller.enqueue({ type: 'text-start', id: textId })
									}
									controller.enqueue({ type: 'text-delta', id: textId, delta: event.text })
									break
								case 'status': {
									closeText()
									closeTool()
									const id = newId()
									toolCallId = id
									controller.enqueue({ type: 'tool-input-start', toolCallId: id, toolName: event.tool, dynamic: true })
									controller.enqueue({ type: 'tool-input-available', toolCallId: id, toolName: event.tool,
										input: { message: event.message } })
									break
								}
								case 'done':
									finish({ type: 'finish', messageId })
									break
								case 'error':
									closeText()
									closeTool()
									finished = true
									controller.error(new Error(chatbotErrorMessage(event.status, event.message)))
									break
							}
							if (!finished) next = await events.next()
						}
						if (!finished) {
							// The connection closed without "done"
							closeText()
							closeTool()
							finished = true
							controller.error(new Error(i18n.t('chatbot.error.interrupted')))
						}
					} catch {
						if (finished) return
						if (signal.aborted) {
							finish({ type: 'abort', messageId })
						} else {
							finished = true
							controller.error(new Error(i18n.t('chatbot.error.interrupted')))
						}
					}
				},
				cancel() {
					void events.return(undefined)
				}
			})
		}
	}
}
