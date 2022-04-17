import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

const WS_URL = 'http://localhost:8080/ws';

class WebSocketService {
  constructor() {
    this.client = null;
    this.connected = false;
    this.subscribers = new Map(); // topic -> array of callbacks
  }

  connect(onConnect, onError) {
    if (this.client && this.connected) {
      if (onConnect) onConnect();
      return;
    }

    this.client = new Client({
      webSocketFactory: () => new SockJS(WS_URL),
      debug: (str) => console.log('[STOMP] ' + str),
      reconnectDelay: 5000,
      heartbeatIncoming: 4000,
      heartbeatOutgoing: 4000,
    });

    this.client.onConnect = () => {
      this.connected = true;
      console.log('✅ Connected to Anti-Cheat WebSocket');
      
      // Re-subscribe to all topics
      this.subscribers.forEach((callbacks, topic) => {
        this.client.subscribe(topic, (message) => {
          const body = JSON.parse(message.body);
          callbacks.forEach(cb => cb(body));
        });
      });

      if (onConnect) onConnect();
    };

    this.client.onStompError = (frame) => {
      console.error('Broker reported error: ' + frame.headers['message']);
      console.error('Additional details: ' + frame.body);
      if (onError) onError(frame);
    };

    this.client.onWebSocketClose = () => {
      this.connected = false;
      console.log('❌ WebSocket connection closed');
    };

    this.client.activate();
  }

  subscribe(topic, callback) {
    if (!this.subscribers.has(topic)) {
      this.subscribers.set(topic, []);
      
      // If already connected, establish the subscription immediately
      if (this.connected && this.client) {
        this.client.subscribe(topic, (message) => {
          const body = JSON.parse(message.body);
          this.subscribers.get(topic).forEach(cb => cb(body));
        });
      }
    }
    
    this.subscribers.get(topic).push(callback);

    // Return an unsubscribe function
    return () => {
      const callbacks = this.subscribers.get(topic);
      const index = callbacks.indexOf(callback);
      if (index > -1) {
        callbacks.splice(index, 1);
      }
    };
  }

  disconnect() {
    if (this.client) {
      this.client.deactivate();
      this.connected = false;
    }
  }
}

// Singleton instance
const wsService = new WebSocketService();
export default wsService;
