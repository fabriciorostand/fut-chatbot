const API_BASE_URL = (
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080'
).replace(/\/$/, '')

export const CHAT_ID_STORAGE_KEY = 'licita-chat-id'
export const FAILED_MESSAGE_STORAGE_KEY = 'licita-failed-message'

/** Status retornado pela API quando a geração do título da primeira mensagem falha. */
export const TITLE_GENERATION_FAILED_STATUS = 502

/** Status retornado pela API quando a mensagem não é aceita, como ao passar do limite de caracteres. */
export const INVALID_MESSAGE_STATUS = 400

/** Mesmo limite de caracteres por mensagem do backend (`MessageRequest`). */
export const MAX_MESSAGE_CHARACTERS = 8000

export interface FailedMessageDraft {
  chatId: string | null
  text: string
  failedAt: number
}

export interface ChatResponse {
  chatId: string
  title: string | null
  createdAt: string
}

export interface MessageHistoryResponse {
  id: string
  sender: 'USER' | 'ASSISTANT'
  content: string
  sentAt: string
  files?: MessageFileResponse[]
}

export interface MessageFileResponse {
  id: string
  name: string
}

export type UploadedFileType =
  | 'NOTICE'
  | 'TERMS_OF_REFERENCE'
  | 'NOTICE_WITH_TERMS'
  | 'COST_SHEET'

export interface UploadedFileResponse {
  id: string
  name: string
  pageCount: number
  emptyPages: number[]
  type: UploadedFileType | null
}

interface PageResponse<T> {
  content: T[]
  last?: boolean
  totalPages?: number
}

export interface MessageStreamChunk {
  content: string
  sources: string[]
  done: boolean
}

export class ApiError extends Error {
  status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function handleResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    throw new ApiError(
      response.status,
      `A requisição falhou com status ${response.status}.`,
    )
  }
  return (await response.json()) as T
}

/**
 * Envia um PDF ou uma planilha (`.xlsx`) para a API. Para PDFs, o backend
 * extrai o texto das páginas; planilhas voltam como `COST_SHEET`, com
 * `pageCount: 0` e `emptyPages: []`. Nos dois casos, o `id` retornado
 * entra em `fileIds` na hora de enviar a mensagem.
 */
export async function uploadFile(
  file: File,
  signal?: AbortSignal,
): Promise<UploadedFileResponse> {
  const formData = new FormData()
  formData.append('file', file)

  let response: Response
  try {
    response = await fetch(`${API_BASE_URL}/api/files`, {
      method: 'POST',
      body: formData,
      signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error
    }
    throw new ApiError(
      0,
      'Não foi possível conectar ao servidor para enviar o arquivo.',
    )
  }

  if (!response.ok) {
    const messagesByStatus: Record<number, string> = {
      413: 'O arquivo é maior que 20 MB.',
      415: 'Este arquivo não é um PDF ou uma planilha (.xlsx) válida.',
      422: 'Este PDF não tem texto selecionável.',
    }
    throw new ApiError(
      response.status,
      messagesByStatus[response.status] ??
        `Não foi possível enviar o arquivo (erro ${response.status}).`,
    )
  }

  return (await response.json()) as UploadedFileResponse
}

/** Lista todos os chats, do mais recente ao mais antigo. */
export async function listChats(): Promise<ChatResponse[]> {
  const chats: ChatResponse[] = []
  let page = 0
  const size = 100

  for (;;) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(size),
      sort: 'createdAt,desc',
    })
    const response = await fetch(`${API_BASE_URL}/api/chats?${params.toString()}`)
    const data = await handleResponse<PageResponse<ChatResponse>>(response)
    chats.push(...data.content)

    const isLastPage =
      data.last ??
      (data.totalPages === undefined ||
        page >= data.totalPages - 1 ||
        data.content.length < size)
    if (isLastPage) break
    page += 1
  }

  return chats
}

/** Carrega todo o histórico paginado do chat, do mais antigo ao mais recente. */
export async function getChatHistory(chatId: string): Promise<MessageHistoryResponse[]> {
  const messages: MessageHistoryResponse[] = []
  let page = 0
  const size = 100

  for (;;) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(size),
      sort: 'sentAt,asc',
    })
    const response = await fetch(
      `${API_BASE_URL}/api/chats/${chatId}/messages?${params.toString()}`,
    )
    const data = await handleResponse<PageResponse<MessageHistoryResponse>>(response)
    messages.push(...data.content)

    const isLastPage =
      data.last ??
      (data.totalPages === undefined ||
        page >= data.totalPages - 1 ||
        data.content.length < size)
    if (isLastPage) break
    page += 1
  }

  return messages
}

async function consumeMessageStream(
  response: Response,
  onChunk: (chunk: MessageStreamChunk) => void,
): Promise<MessageStreamChunk[]> {
  if (!response.body) {
    throw new Error('O servidor não retornou o corpo da resposta.')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  const received: MessageStreamChunk[] = []
  let buffer = ''

  const emitEvent = (rawEvent: string) => {
    const dataLines = rawEvent
      .split(/\r?\n/)
      .filter((line) => line.startsWith('data:'))
      .map((line) => line.slice('data:'.length).trimStart())

    if (dataLines.length === 0) return

    const payload = dataLines.join('\n')
    if (!payload || payload === '[DONE]') return

    try {
      const chunk = JSON.parse(payload) as MessageStreamChunk
      received.push(chunk)
      onChunk(chunk)
    } catch {
      // Evento parcial ou heartbeat do servidor: ignora.
    }
  }

  for (;;) {
    const { done, value } = await reader.read()
    if (done) break

    buffer += decoder.decode(value, { stream: true })

    let separatorIndex = buffer.indexOf('\n\n')
    while (separatorIndex !== -1) {
      emitEvent(buffer.slice(0, separatorIndex))
      buffer = buffer.slice(separatorIndex + 2)
      separatorIndex = buffer.indexOf('\n\n')
    }
  }

  buffer += decoder.decode()
  if (buffer.trim()) emitEvent(buffer)

  return received
}

async function throwIfResponseNotOk(response: Response): Promise<void> {
  if (!response.ok) {
    throw new ApiError(
      response.status,
      `A requisição falhou com status ${response.status}.`,
    )
  }
}

/**
 * Envia uma mensagem para um chat existente e consome o streaming (SSE) da resposta.
 * `onChunk` é chamado a cada evento recebido com o pedaço de texto (`content`).
 */
export async function sendMessageStream(
  chatId: string,
  message: string,
  onChunk: (chunk: MessageStreamChunk) => void,
  signal?: AbortSignal,
  fileIds: string[] = [],
): Promise<MessageStreamChunk[]> {
  const response = await fetch(`${API_BASE_URL}/api/chats/${chatId}/messages`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
    },
    body: JSON.stringify({ message, fileIds }),
    signal,
  })

  await throwIfResponseNotOk(response)
  return consumeMessageStream(response, onChunk)
}

/**
 * Envia a primeira mensagem de uma conversa ainda não criada: o backend gera o
 * título, cria o chat e só então responde em streaming. O `chatId` do chat
 * criado volta no cabeçalho `X-Chat-Id` e é avisado via `onChatCreated`.
 */
export async function sendFirstMessageStream(
  message: string,
  onChunk: (chunk: MessageStreamChunk) => void,
  signal?: AbortSignal,
  onChatCreated?: (chatId: string) => void,
  fileIds: string[] = [],
): Promise<MessageStreamChunk[]> {
  const response = await fetch(`${API_BASE_URL}/api/chats/first-message`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
    },
    body: JSON.stringify({ message, fileIds }),
    signal,
  })

  await throwIfResponseNotOk(response)

  const chatId = response.headers.get('X-Chat-Id')
  if (chatId) onChatCreated?.(chatId)

  return consumeMessageStream(response, onChunk)
}
