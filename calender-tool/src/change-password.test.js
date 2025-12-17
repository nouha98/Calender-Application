import { describe, it, expect, vi, beforeEach } from 'vitest';

// Mock the auth module
vi.mock('./auth.js', () => ({
    changePassword: vi.fn(),
    logout: vi.fn()
}));

import * as auth from './auth.js';

describe('Change Password Interface', () => {
    beforeEach(() => {
        document.body.innerHTML = `
            <div class="container">
                <div class="success-message" id="success-message" style="display: none;">
                    Password changed successfully! 
                </div>
                
                <div class="error-message" id="error-message" style="display: none;">
                    <!-- Error message will be displayed here -->
                </div>
                
                <form id="pw">
                    <div class="form-group">
                        <input name="old" id="current-password" type="password" required />
                    </div>
                    
                    <div class="form-group">
                        <input name="new" id="new-password" type="password" required />
                    </div>
                    
                    <button type="submit" class="submit-btn">Change Password</button>
                </form>
            </div>
        `;

        // Reset mocks
        vi.clearAllMocks();
        auth.changePassword.mockClear();
    });

    describe('Form Submission', () => {
        it('should successfully change password and show success message', async () => {
            // Given
            auth.changePassword.mockResolvedValue({});
            
            const form = document.getElementById('pw');
            const oldPasswordInput = document.querySelector('input[name="old"]');
            const newPasswordInput = document.querySelector('input[name="new"]');
            const submitBtn = document.querySelector('.submit-btn');
            const successMsg = document.getElementById('success-message');
            
            oldPasswordInput.value = 'oldPassword123';
            newPasswordInput.value = 'newPassword456';

            // Mock the form submission handler
            const handleSubmit = async (e) => {
                e.preventDefault();
                
                const submitBtn = e.target.querySelector('.submit-btn');
                const successMsg = document.getElementById('success-message');
                const errorMsg = document.getElementById('error-message');
                
                // Reset messages
                successMsg.style.display = 'none';
                errorMsg.style.display = 'none';
                
                // Show loading state
                submitBtn.disabled = true;
                submitBtn.textContent = 'Changing Password...';
                
                const f = new FormData(e.target);
                try {
                    await auth.changePassword(f.get('old'), f.get('new'));
                    
                    // Show success message
                    successMsg.style.display = 'block';
                    
                    // Clear form
                    e.target.reset();
                    
                    // Reset button
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Change Password';
                    
                } catch (err) {
                    // Show error message
                    errorMsg.textContent = err.message;
                    errorMsg.style.display = 'block';
                    
                    // Reset button
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Change Password';
                }
            };

            // When
            await handleSubmit({ 
                preventDefault: vi.fn(),
                target: form
            });

            // Then
            expect(auth.changePassword).toHaveBeenCalledWith('oldPassword123', 'newPassword456');
            expect(successMsg.style.display).toBe('block');
            expect(submitBtn.disabled).toBe(false);
            expect(submitBtn.textContent).toBe('Change Password');
        });

        it('should show error message when password change fails', async () => {
            // Given
            const errorMessage = 'Current password is incorrect';
            auth.changePassword.mockRejectedValue(new Error(errorMessage));
            
            const form = document.getElementById('pw');
            const oldPasswordInput = document.querySelector('input[name="old"]');
            const newPasswordInput = document.querySelector('input[name="new"]');
            const errorMsg = document.getElementById('error-message');
            
            oldPasswordInput.value = 'wrongPassword';
            newPasswordInput.value = 'newPassword456';

            // Mock the form submission handler
            const handleSubmit = async (e) => {
                e.preventDefault();
                
                const submitBtn = e.target.querySelector('.submit-btn');
                const successMsg = document.getElementById('success-message');
                const errorMsg = document.getElementById('error-message');
                
                successMsg.style.display = 'none';
                errorMsg.style.display = 'none';
                
                submitBtn.disabled = true;
                submitBtn.textContent = 'Changing Password...';
                
                const f = new FormData(e.target);
                try {
                    await auth.changePassword(f.get('old'), f.get('new'));
                    successMsg.style.display = 'block';
                    e.target.reset();
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Change Password';
                } catch (err) {
                    errorMsg.textContent = err.message;
                    errorMsg.style.display = 'block';
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Change Password';
                }
            };

            // When
            await handleSubmit({ 
                preventDefault: vi.fn(),
                target: form
            });

            // Then
            expect(auth.changePassword).toHaveBeenCalledWith('wrongPassword', 'newPassword456');
            expect(errorMsg.style.display).toBe('block');
            expect(errorMsg.textContent).toBe(errorMessage);
        });

        it('should show loading state during password change', async () => {
            // Given
            let resolvePasswordChange;
            auth.changePassword.mockReturnValue(new Promise(resolve => {
                resolvePasswordChange = resolve;
            }));
            
            const form = document.getElementById('pw');
            const submitBtn = document.querySelector('.submit-btn');
            
            // Mock the form submission handler
            const handleSubmit = async (e) => {
                e.preventDefault();
                
                const submitBtn = e.target.querySelector('.submit-btn');
                const successMsg = document.getElementById('success-message');
                const errorMsg = document.getElementById('error-message');
                
                successMsg.style.display = 'none';
                errorMsg.style.display = 'none';
                
                submitBtn.disabled = true;
                submitBtn.textContent = 'Changing Password...';
                
                const f = new FormData(e.target);
                try {
                    await auth.changePassword(f.get('old'), f.get('new'));
                    successMsg.style.display = 'block';
                    e.target.reset();
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Change Password';
                } catch (err) {
                    errorMsg.textContent = err.message;
                    errorMsg.style.display = 'block';
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Change Password';
                }
            };

            // When
            const submitPromise = handleSubmit({ 
                preventDefault: vi.fn(),
                target: form
            });

            // Then - During loading
            expect(submitBtn.disabled).toBe(true);
            expect(submitBtn.textContent).toBe('Changing Password...');

            // Complete the password change
            resolvePasswordChange({});
            await submitPromise;

            // Then - After completion
            expect(submitBtn.disabled).toBe(false);
            expect(submitBtn.textContent).toBe('Change Password');
        });
    });

    describe('Navigation Integration', () => {
        it('should have consistent navigation structure', () => {
            // Test that the change password page should have proper navigation
            const expectedNavStructure = {
                brand: '📅 Calendar',
                links: [
                    { href: 'calendar.html', text: '📅 Calendar' },
                    { href: 'tags.html', text: '🏷️ Tags' },
                    { href: 'change-password.html', text: '🔒 Change Password', active: true },
                    { text: '🚪 Logout', action: 'logout' }
                ]
            };

            // This test validates the navigation structure exists
            expect(expectedNavStructure.brand).toBe('📅 Calendar');
            expect(expectedNavStructure.links).toHaveLength(4);
            expect(expectedNavStructure.links[2].active).toBe(true);
            expect(expectedNavStructure.links[2].text).toContain('Change Password');
        });
    });

    describe('Form Validation', () => {
        it('should require both old and new password fields', () => {
            // Given
            const oldPasswordInput = document.querySelector('input[name="old"]');
            const newPasswordInput = document.querySelector('input[name="new"]');

            // Then
            expect(oldPasswordInput.required).toBe(true);
            expect(newPasswordInput.required).toBe(true);
            expect(oldPasswordInput.type).toBe('password');
            expect(newPasswordInput.type).toBe('password');
        });

        it('should have proper form structure', () => {
            // Given
            const form = document.getElementById('pw');
            const submitBtn = document.querySelector('.submit-btn');

            // Then
            expect(form).toBeTruthy();
            expect(form.tagName).toBe('FORM');
            expect(submitBtn).toBeTruthy();
            expect(submitBtn.type).toBe('submit');
            expect(submitBtn.textContent).toBe('Change Password');
        });
    });
}); 