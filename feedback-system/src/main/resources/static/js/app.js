// ==================== 설정 ====================
const CONFIG = {
    backendUrl: window.location.origin, // 현재 도메인을 자동으로 사용
    wsEndpoint: '/ws',
    feedbackTopic: '/topic/feedback',
    captureApi: '/api/feedback/capture',
    defaultUserId: 'USER-' + Math.random().toString(36).substr(2, 9)
};

// ==================== DOM 요소 ====================
const elements = {
    startButton: document.getElementById('startButton'),
    startContainer: document.getElementById('startContainer'),
    video: document.getElementById('screenVideo'),
    noVideoPlaceholder: document.getElementById('noVideoPlaceholder'),
    feedbackControls: document.getElementById('feedbackControls'),
    feedbackButtons: document.querySelectorAll('.feedback-btn'),
    capturesContainer: document.getElementById('capturesContainer'),
    placeholder: document.getElementById('placeholder'),
    lectureIdInput: document.getElementById('lectureIdInput'),
    connectionStatus: document.getElementById('connectionStatus'),
    statusIndicator: document.getElementById('statusIndicator'),
    statusText: document.getElementById('statusText')
};

// ==================== 전역 변수 ====================
let mediaStream = null;
let stompClient = null;
let canvas = document.createElement('canvas');

// ==================== WebSocket 연결 ====================
function connectWebSocket() {
    updateConnectionStatus('connecting', '서버 연결 중...');
    
    try {
        const socket = new SockJS(`${CONFIG.backendUrl}${CONFIG.wsEndpoint}`);
        stompClient = Stomp.over(socket);
        
        // STOMP 디버그 로그 비활성화 (프로덕션 환경)
        stompClient.debug = null;
        
        stompClient.connect({}, 
            function onConnect(frame) {
                console.log('✅ WebSocket connected:', frame.command);
                updateConnectionStatus('connected', '서버 연결됨');
                
                // 피드백 토픽 구독
                stompClient.subscribe(CONFIG.feedbackTopic, function (notification) {
                    try {
                        const feedbackData = JSON.parse(notification.body);
                        console.log('📩 Feedback received:', feedbackData);
                        displayCapturedImage(feedbackData);
                    } catch (error) {
                        console.error('❌ Failed to parse feedback:', error);
                    }
                });
            },
            function onError(error) {
                console.error('❌ WebSocket connection error:', error);
                updateConnectionStatus('disconnected', '서버 연결 실패');
                
                // 재연결 시도
                setTimeout(() => {
                    console.log('🔄 Attempting to reconnect...');
                    connectWebSocket();
                }, 5000);
            }
        );
    } catch (error) {
        console.error('❌ Failed to establish WebSocket connection:', error);
        updateConnectionStatus('disconnected', '연결 오류');
    }
}

// ==================== 연결 상태 업데이트 ====================
function updateConnectionStatus(status, message) {
    elements.connectionStatus.classList.remove('hidden');
    elements.statusText.textContent = message;
    
    const statusColors = {
        'connecting': 'bg-yellow-500',
        'connected': 'bg-green-500',
        'disconnected': 'bg-red-500'
    };
    
    elements.statusIndicator.className = `w-3 h-3 rounded-full ${statusColors[status]} mr-2`;
    
    if (status === 'connecting') {
        elements.statusIndicator.classList.add('pulse');
    } else {
        elements.statusIndicator.classList.remove('pulse');
    }
}

// ==================== 화면 공유 ====================
elements.startButton.addEventListener('click', async () => {
    const lectureId = elements.lectureIdInput.value.trim();
    
    if (!lectureId) {
        alert('⚠️ 강의 ID를 입력해주세요.');
        elements.lectureIdInput.focus();
        return;
    }
    
    try {
        // 화면 공유 API 호출
        mediaStream = await navigator.mediaDevices.getDisplayMedia({
            video: { 
                cursor: "always", 
                displaySurface: "monitor",
                width: { ideal: 1920 },
                height: { ideal: 1080 }
            },
            audio: false
        });
        
        elements.video.srcObject = mediaStream;
        elements.video.onloadedmetadata = () => {
            elements.video.play();
            elements.noVideoPlaceholder.classList.add('hidden');
            elements.startContainer.classList.add('hidden');
            elements.feedbackControls.classList.remove('hidden');
            
            console.log('🎥 Screen sharing started for lecture:', lectureId);
        };
        
        // 화면 공유 중지 이벤트 처리
        mediaStream.getVideoTracks()[0].onended = () => {
            stopScreenSharing();
        };
        
    } catch (error) {
        console.error('❌ Screen sharing error:', error);
        
        if (error.name === 'NotAllowedError') {
            alert('⚠️ 화면 공유 권한이 거부되었습니다. 브라우저 설정을 확인해주세요.');
        } else if (error.name === 'NotFoundError') {
            alert('⚠️ 공유할 화면을 찾을 수 없습니다.');
        } else {
            alert('⚠️ 화면 공유를 시작할 수 없습니다: ' + error.message);
        }
    }
});

function stopScreenSharing() {
    if (mediaStream) {
        mediaStream.getTracks().forEach(track => track.stop());
        mediaStream = null;
    }
    
    elements.video.srcObject = null;
    elements.noVideoPlaceholder.classList.remove('hidden');
    elements.startContainer.classList.remove('hidden');
    elements.feedbackControls.classList.add('hidden');
    
    console.log('🛑 Screen sharing stopped');
}

// ==================== 피드백 버튼 이벤트 ====================
elements.feedbackButtons.forEach(button => {
    button.addEventListener('click', function() {
        if (!mediaStream || !mediaStream.active) {
            alert('⚠️ 먼저 화면 공유를 시작해주세요.');
            return;
        }
        
        const feedbackType = this.dataset.feedback;
        
        // 버튼 클릭 피드백 애니메이션
        this.classList.add('scale-95');
        setTimeout(() => this.classList.remove('scale-95'), 100);
        
        captureAndSend(feedbackType);
    });
});

// ==================== 캡처 및 전송 ====================
function captureAndSend(feedbackType) {
    try {
        // 캔버스에 현재 비디오 프레임 캡처
        canvas.width = elements.video.videoWidth;
        canvas.height = elements.video.videoHeight;
        const context = canvas.getContext('2d');
        context.drawImage(elements.video, 0, 0, canvas.width, canvas.height);
        
        // PNG로 변환 (Base64)
        const screenshotBase64 = canvas.toDataURL('image/png');
        
        const lectureId = elements.lectureIdInput.value.trim();
        
        // 서버로 전송할 페이로드 구성
        const payload = {
            lectureId: lectureId,
            userId: CONFIG.defaultUserId,
            feedback: feedbackType,
            timestamp: new Date().toISOString(),
            screenshotBase64: screenshotBase64
        };
        
        console.log('📤 Sending feedback:', {
            lectureId,
            feedback: feedbackType,
            imageSize: (screenshotBase64.length / 1024).toFixed(2) + ' KB'
        });
        
        // HTTP POST 요청으로 백엔드에 전송
        fetch(`${CONFIG.backendUrl}${CONFIG.captureApi}`, {
            method: 'POST',
            headers: { 
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(payload)
        })
        .then(response => {
            if (!response.ok) {
                throw new Error(`Server responded with ${response.status}: ${response.statusText}`);
            }
            return response.text();
        })
        .then(data => {
            console.log('✅ Feedback sent successfully:', data);
            showToast('피드백이 전송되었습니다! 🎉', 'success');
        })
        .catch(error => {
            console.error('❌ Failed to send feedback:', error);
            showToast('피드백 전송 실패: ' + error.message, 'error');
        });
        
    } catch (error) {
        console.error('❌ Capture error:', error);
        showToast('캡처 중 오류 발생', 'error');
    }
}

// ==================== 피드백 수신 및 표시 ====================
function displayCapturedImage(data) {
    // placeholder 제거
    if (elements.placeholder && elements.placeholder.parentNode) {
        elements.placeholder.remove();
        elements.placeholder = null;
    }
    
    // 새로운 피드백 카드 생성
    const captureWrapper = document.createElement('div');
    captureWrapper.className = 'p-4 bg-gray-700 rounded-lg shadow-md animate-fade-in border-l-4 border-cyan-500';
    
    const fullImageUrl = `${CONFIG.backendUrl}${data.imageUrl}`;
    const timestamp = new Date(data.timestamp).toLocaleString('ko-KR');
    
    captureWrapper.innerHTML = `
        <div class="flex justify-between items-center mb-2">
            <h3 class="text-lg font-semibold text-white">${escapeHtml(data.feedback)}</h3>
            <span class="text-sm text-gray-400">${timestamp}</span>
        </div>
        <img src="${fullImageUrl}" 
             class="rounded-md border-2 border-gray-600 w-full cursor-pointer hover:border-cyan-500 transition" 
             alt="Captured Screen"
             onclick="window.open('${fullImageUrl}', '_blank')"
             loading="lazy">
        <div class="flex justify-between items-center mt-2">
            <p class="text-xs text-gray-400">📊 ${escapeHtml(data.message)}</p>
            <span class="text-xs text-cyan-400">강의: ${escapeHtml(data.lectureId)}</span>
        </div>
    `;
    
    // 최신 피드백을 상단에 표시
    elements.capturesContainer.prepend(captureWrapper);
    
    // 스크롤을 최상단으로
    elements.capturesContainer.scrollTop = 0;
    
    console.log('📊 Feedback displayed:', data.feedback);
}

// ==================== 유틸리티 함수 ====================
function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

function showToast(message, type = 'info') {
    const toast = document.createElement('div');
    const bgColors = {
        'success': 'bg-green-500',
        'error': 'bg-red-500',
        'info': 'bg-blue-500'
    };
    
    toast.className = `fixed bottom-4 right-4 ${bgColors[type]} text-white px-6 py-3 rounded-lg shadow-lg z-50 animate-fade-in`;
    toast.textContent = message;
    
    document.body.appendChild(toast);
    
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(20px)';
        toast.style.transition = 'all 0.3s ease-out';
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

// ==================== 초기화 ====================
document.addEventListener('DOMContentLoaded', () => {
    console.log('🚀 Application initialized');
    console.log('📡 Backend URL:', CONFIG.backendUrl);
    
    // WebSocket 연결 시작
    connectWebSocket();
    
    // 페이지 종료 시 화면 공유 중지
    window.addEventListener('beforeunload', () => {
        if (mediaStream) {
            stopScreenSharing();
        }
    });
});
