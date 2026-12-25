import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { environment } from '../../../environments/environment';
import { ChangeDetectorRef, Component } from '@angular/core';

interface AiAssistantResponse {
  answer: string;
  model: string;
  toolsUsed: string[];
  sources: string[];
}

interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
  model?: string;
  toolsUsed?: string[];
  sources?: string[];
}

@Component({
  selector: 'app-ai-assistant',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './ai-assistant.html',
  styleUrl: './ai-assistant.css'
})
export class AiAssistantComponent {
  message = '';
  messages: ChatMessage[] = [];
  loading = false;
  error = '';

  private readonly apiUrl = `${environment.apiUrl}/ai/assistant`;

  constructor(
  private readonly http: HttpClient,
  private readonly cdr: ChangeDetectorRef
   ) {}

  sendMessage(): void {
    const prompt = this.message.trim();

    if (!prompt || this.loading || prompt.length > 4000) {
      return;
    }

    this.messages.push({ role: 'user', content: prompt });
    this.message = '';
    this.error = '';
    this.loading = true;

    this.http.post<AiAssistantResponse>(this.apiUrl, {
      message: prompt
    }).subscribe({
      next: (response) => {
        this.messages.push({
          role: 'assistant',
          content: response.answer,
          model: response.model,
          toolsUsed: response.toolsUsed ?? [],
          sources: response.sources ?? []
        });
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.error =
          err?.error?.message ||
          err?.error?.error ||
          'Unable to get a response from AI Assistant. Please try again.';
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  usePrompt(prompt: string): void {
    this.message = prompt;
  }

  clearConversation(): void {
    if (!this.loading) {
      this.messages = [];
      this.error = '';
    }
  }
}
