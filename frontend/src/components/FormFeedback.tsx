import type { Feedback } from './feedback'

interface FormFeedbackProps {
  feedback: Feedback | null
}

export function FormFeedback({ feedback }: FormFeedbackProps) {
  if (!feedback) {
    return null
  }

  return (
    <div
      className={`form-feedback form-feedback--${feedback.kind}`}
      role={feedback.kind === 'error' ? 'alert' : 'status'}
    >
      {feedback.title && <strong>{feedback.title}</strong>}
      <p>{feedback.message}</p>
      {feedback.requestId && (
        <small>Referência da requisição: {feedback.requestId}</small>
      )}
    </div>
  )
}
