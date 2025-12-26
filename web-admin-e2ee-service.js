/**
 * E2EE Service for Web Admin
 * Copy this file to your web admin project
 */
class E2EEService {
    constructor() {
        this.keyPair = null;
        this.conversationKeys = new Map();
    }

    // 1. Khởi tạo khi login
    async initialize() {
        this.keyPair = nacl.box.keyPair();
        console.log('✅ E2EE ready');
        return true;
    }

    // 2. Đăng ký public key với server
    async registerPublicKey() {
        const publicKey = nacl.util.encodeBase64(this.keyPair.publicKey);
        
        const response = await fetch('/api/e2ee/register-key', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${localStorage.getItem('authToken')}`
            },
            body: JSON.stringify({ publicKey })
        });
        
        return await response.json();
    }

    // 3. Lấy public key của customer
    async getPublicKey(userId) {
        const response = await fetch(`/api/e2ee/public-key/${userId}`, {
            headers: { 'Authorization': `Bearer ${localStorage.getItem('authToken')}` }
        });
        
        const result = await response.json();
        return result.e2eeEnabled ? nacl.util.decodeBase64(result.publicKey) : null;
    }

    // 4. Tạo conversation key
    async getConversationKey(userId, conversationId) {
        const cacheKey = `${userId}:${conversationId}`;
        
        if (this.conversationKeys.has(cacheKey)) {
            return this.conversationKeys.get(cacheKey);
        }

        const theirPublicKey = await this.getPublicKey(userId);
        const sharedSecret = nacl.box.before(theirPublicKey, this.keyPair.secretKey);
        
        // Simple key derivation (same as Flutter)
        const conversationKey = sharedSecret; // Or use HKDF if needed
        
        this.conversationKeys.set(cacheKey, conversationKey);
        return conversationKey;
    }

    // 5. MÃ HÓA tin nhắn
    async encryptMessage(plaintext, userId, conversationId) {
        const conversationKey = await this.getConversationKey(userId, conversationId);
        const nonce = nacl.randomBytes(24);
        const message = nacl.util.decodeUTF8(plaintext);
        const encrypted = nacl.secretbox(message, nonce, conversationKey);
        
        // Nonce + encrypted
        const combined = new Uint8Array(nonce.length + encrypted.length);
        combined.set(nonce);
        combined.set(encrypted, nonce.length);
        
        return nacl.util.encodeBase64(combined);
    }

    // 6. GIẢI MÃ tin nhắn
    async decryptMessage(encryptedMessage, userId, conversationId) {
        const conversationKey = await this.getConversationKey(userId, conversationId);
        const combined = nacl.util.decodeBase64(encryptedMessage);
        
        const nonce = combined.slice(0, 24);
        const ciphertext = combined.slice(24);
        
        const decrypted = nacl.secretbox.open(ciphertext, nonce, conversationKey);
        if (!decrypted) throw new Error('Decryption failed');
        
        return nacl.util.encodeUTF8(decrypted);
    }
}

// Singleton
const e2eeService = new E2EEService();
