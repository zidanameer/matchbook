import { Injectable, NgZone, OnDestroy, signal } from '@angular/core';
import { Client, StompSubscription } from '@stomp/stompjs';

/**
 * Thin wrapper around the STOMP-over-WebSocket connection. Subscriptions made
 * while the socket is down are replayed automatically on (re)connect, so the
 * store never has to care about connection state.
 */
@Injectable({ providedIn: 'root' })
export class StreamService implements OnDestroy {
  readonly connected = signal(false);

  private readonly client: Client;
  private readonly handlers = new Map<string, (body: unknown) => void>();
  private subscriptions: StompSubscription[] = [];

  constructor(private readonly zone: NgZone) {
    const protocol = location.protocol === 'https:' ? 'wss' : 'ws';
    this.client = new Client({
      brokerURL: `${protocol}://${location.host}/ws`,
      reconnectDelay: 2000,
      onConnect: () => {
        this.zone.run(() => this.connected.set(true));
        this.resubscribeAll();
      },
      onWebSocketClose: () => this.zone.run(() => this.connected.set(false)),
    });
    this.client.activate();
  }

  /** Registers (or replaces) the handler for a topic and subscribes when connected. */
  subscribe(topic: string, handler: (body: unknown) => void): void {
    this.handlers.set(topic, handler);
    if (this.client.connected) {
      this.subscriptions.push(this.createSubscription(topic, handler));
    }
  }

  /** Drops every topic subscription; used when switching symbols. */
  clear(): void {
    this.handlers.clear();
    this.subscriptions.forEach((s) => {
      try {
        s.unsubscribe();
      } catch {
        // Socket already gone; the broker forgets the subscription anyway.
      }
    });
    this.subscriptions = [];
  }

  private resubscribeAll(): void {
    this.subscriptions = [];
    this.handlers.forEach((handler, topic) => {
      this.subscriptions.push(this.createSubscription(topic, handler));
    });
  }

  private createSubscription(topic: string, handler: (body: unknown) => void): StompSubscription {
    return this.client.subscribe(topic, (message) =>
      this.zone.run(() => handler(JSON.parse(message.body))),
    );
  }

  ngOnDestroy(): void {
    void this.client.deactivate();
  }
}
