// calender-tool/src/tags.test.js
import {
    describe,
    test,
    expect,
    vi,
    beforeEach,
    afterEach
} from 'vitest';
import * as api from './api';
import * as auth from './auth';
import { initTagsPage } from './tags'; // Import the new function

// Mock dependencies
vi.mock('./api', () => ({
    getToken: vi.fn(),
    getTags: vi.fn(),
    createTag: vi.fn(),
    updateTag: vi.fn(),
    deleteTag: vi.fn(),
}));

vi.mock('./auth', () => ({
    logout: vi.fn(),
}));

describe('tags.js', () => {
    let $tableBody, $form, $nameIn, $colorIn, $logoutBtn;

    beforeEach(() => {
        // Set up the DOM
        document.body.innerHTML = `
      <table id="tags-table"><tbody></tbody></table>
      <form id="new-tag-form">
        <input id="tag-name" />
        <input id="tag-color" type="color" />
        <button>Create</button>
      </form>
      <button id="logout-btn">Logout</button>
    `;

        // Assign DOM elements
        $tableBody = document.querySelector('#tags-table tbody');
        $form = document.getElementById('new-tag-form');
        $nameIn = document.getElementById('tag-name');
        $colorIn = document.getElementById('tag-color');
        $logoutBtn = document.getElementById('logout-btn');

        // Mock API and auth functions
        api.getToken.mockReturnValue('test-token'); // Assume user is logged in by default
        api.getTags.mockResolvedValue([]);
        window.alert = vi.fn();
        window.confirm = vi.fn();
        window.prompt = vi.fn();

        // Mock window.location
        Object.defineProperty(window, 'location', {
            writable: true,
            value: { href: '' },
        });

        // Reset mocks
        vi.clearAllMocks();
    });

    afterEach(() => {
        document.body.innerHTML = '';
    });

    test('should redirect to login if no token is present on initialization', async () => {
        api.getToken.mockReturnValue(null);
        initTagsPage();
        expect(window.location.href).toBe('/views/login.html');
    });

    test('should fetch and display tags on initialization', async () => {
        const tags = [{
            id: 1,
            name: 'Work',
            color: '#ff0000'
        }];
        api.getTags.mockResolvedValue(tags);

        initTagsPage();

        // Wait for the refresh to complete
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.getTags).toHaveBeenCalledOnce();
        expect($tableBody.children.length).toBe(1);
        expect($tableBody.innerHTML).toContain('Work');
    });

    test('should fetch and display tags on initialization', async () => {
        const tags = [{
            id: 1,
            name: 'Work',
            color: '#ff0000'
        }];
        api.getTags.mockResolvedValue(tags);

        initTagsPage();

        // Wait for the refresh to complete
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.getTags).toHaveBeenCalledOnce();
        expect($tableBody.children.length).toBe(1);
        expect($tableBody.innerHTML).toContain('Work');
    });

    test('should create a new tag on form submission', async () => {
        api.createTag.mockResolvedValue({});
        $nameIn.value = 'New Tag';
        $colorIn.value = '#00ff00';

        initTagsPage(); // Initialize listeners

        $form.dispatchEvent(new Event('submit'));

        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.createTag).toHaveBeenCalledWith({ name: 'New Tag', color: '#00ff00' });
        expect($nameIn.value).toBe('');
        // Initial load + refresh after create
        expect(api.getTags).toHaveBeenCalledTimes(2);
    });

    test('should update a tag when edit button is clicked', async () => {
        const tags = [{
            id: 1,
            name: 'Old Name',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        api.updateTag.mockResolvedValue({});
        window.prompt.mockReturnValueOnce('New Name').mockReturnValueOnce('#ffffff');

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        // Simulate delegated click
        const editBtn = $tableBody.querySelector('.edit-btn');
        editBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.updateTag).toHaveBeenCalledWith('1', { name: 'New Name', color: '#ffffff' });
        // Initial load + refresh after update
        expect(api.getTags).toHaveBeenCalledTimes(2);
    });

    test('should delete a tag when delete button is clicked', async () => {
        const tags = [{
            id: 1,
            name: 'ToDelete',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        api.deleteTag.mockResolvedValue({});
        window.confirm.mockReturnValue(true);

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        // Simulate delegated click
        const deleteBtn = $tableBody.querySelector('.del-btn');
        deleteBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.deleteTag).toHaveBeenCalledWith('1');
        // Initial load + refresh after delete
        expect(api.getTags).toHaveBeenCalledTimes(2);
    });

    test('should call logout when logout button is clicked', () => {
        initTagsPage();
        $logoutBtn.click();
        expect(auth.logout).toHaveBeenCalled();
    });

    // Additional tests for error handling and edge cases to improve coverage
    test('should handle error when creating tag fails', async () => {
        api.createTag.mockRejectedValue(new Error('Creation failed'));
        $nameIn.value = 'New Tag';
        $colorIn.value = '#00ff00';

        initTagsPage();
        $form.dispatchEvent(new Event('submit'));
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(window.alert).toHaveBeenCalledWith('Creation failed');
    });

    test('should handle error when fetching tags fails', async () => {
        api.getTags.mockRejectedValue(new Error('Fetch failed'));

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(window.alert).toHaveBeenCalledWith('Fetch failed');
    });

    test('should not update tag when edit name prompt is cancelled', async () => {
        const tags = [{
            id: 1,
            name: 'Old Name',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        window.prompt.mockReturnValueOnce(null); // Cancel first prompt

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        const editBtn = $tableBody.querySelector('.edit-btn');
        editBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.updateTag).not.toHaveBeenCalled();
    });

    test('should not update tag when edit color prompt is cancelled', async () => {
        const tags = [{
            id: 1,
            name: 'Old Name',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        window.prompt.mockReturnValueOnce('New Name').mockReturnValueOnce(null); // Cancel second prompt

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        const editBtn = $tableBody.querySelector('.edit-btn');
        editBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.updateTag).not.toHaveBeenCalled();
    });

    test('should handle error when updating tag fails', async () => {
        const tags = [{
            id: 1,
            name: 'Old Name',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        api.updateTag.mockRejectedValue(new Error('Update failed'));
        window.prompt.mockReturnValueOnce('New Name').mockReturnValueOnce('#ffffff');

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        const editBtn = $tableBody.querySelector('.edit-btn');
        editBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(window.alert).toHaveBeenCalledWith('Update failed');
    });

    test('should not delete tag when confirmation is declined', async () => {
        const tags = [{
            id: 1,
            name: 'ToDelete',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        window.confirm.mockReturnValue(false); // Decline confirmation

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        const deleteBtn = $tableBody.querySelector('.del-btn');
        deleteBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(api.deleteTag).not.toHaveBeenCalled();
    });

    test('should handle error when deleting tag fails', async () => {
        const tags = [{
            id: 1,
            name: 'ToDelete',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);
        api.deleteTag.mockRejectedValue(new Error('Delete failed'));
        window.confirm.mockReturnValue(true);

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        const deleteBtn = $tableBody.querySelector('.del-btn');
        deleteBtn.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        expect(window.alert).toHaveBeenCalledWith('Delete failed');
    });

    test('should handle click on table body without hitting edit or delete button', async () => {
        const tags = [{
            id: 1,
            name: 'Test Tag',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        // Click on table body but not on a button
        $tableBody.click();
        await new Promise(resolve => setTimeout(resolve, 0));

        // Should not call any API methods
        expect(api.updateTag).not.toHaveBeenCalled();
        expect(api.deleteTag).not.toHaveBeenCalled();
    });

    test('should handle click on row element but not edit/delete button', async () => {
        const tags = [{
            id: 1,
            name: 'Test Tag',
            color: '#000000'
        }];
        api.getTags.mockResolvedValue(tags);

        initTagsPage();
        await new Promise(resolve => setTimeout(resolve, 0));

        // Click on the row itself, not the buttons
        const row = $tableBody.querySelector('tr');
        const clickEvent = new Event('click', { bubbles: true });
        Object.defineProperty(clickEvent, 'target', {
            value: row,
            enumerable: true
        });
        $tableBody.dispatchEvent(clickEvent);
        await new Promise(resolve => setTimeout(resolve, 0));

        // Should not call any API methods
        expect(api.updateTag).not.toHaveBeenCalled();
        expect(api.deleteTag).not.toHaveBeenCalled();
    });
});