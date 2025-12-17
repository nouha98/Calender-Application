// src/tags.js
import { getTags, createTag, updateTag, deleteTag } from './api.js';
import { logout } from './auth.js';
import { getToken } from './api.js';

function initTagsPage() {
  // Simple guard: redirect to login if no token
  if (!getToken()) {
    location.href = '/views/login.html';
    return; // Stop execution if not authenticated
  }

  const $tableBody = document.querySelector('#tags-table tbody');
  const $form = document.getElementById('new-tag-form');
  const $nameIn = document.getElementById('tag-name');
  const $colorIn = document.getElementById('tag-color');
  const logoutBtn = document.getElementById('logout-btn');

  // --- Data Fetching and Rendering ---
  async function refresh() {
    $tableBody.innerHTML = ''; // Clear existing rows
    try {
      const tags = await getTags();
      tags.forEach(t => {
        const row = document.createElement('tr');
        // Use data attributes to store the tag ID directly on the row
        row.dataset.tagId = t.id;
        row.dataset.tagName = t.name;
        row.dataset.tagColor = t.color;

        row.innerHTML = `
          <td>${t.id}</td>
          <td>${t.name}</td>
          <td><span class="color-box" style="background:${t.color}"></span> ${t.color}</td>
          <td><button class="edit-btn">✏️</button></td>
          <td><button class="del-btn">🗑️</button></td>
        `;
        $tableBody.appendChild(row);
      });
    } catch (err) {
      alert(err.message);
    }
  }

  // --- Event Listeners (Delegated) ---
  $tableBody.addEventListener('click', async (e) => {
    const target = e.target;
    const row = target.closest('tr');
    if (!row) return; // Click was not on a button inside a row

    const id = row.dataset.tagId;
    const name = row.dataset.tagName;
    const color = row.dataset.tagColor;

    // Handle Edit Button Click
    if (target.classList.contains('edit-btn')) {
      const newName = prompt('New name', name);
      if (newName === null) return;
      const newColor = prompt('New color (hex)', color);
      if (newColor === null) return;
      try {
        await updateTag(id, { name: newName, color: newColor });
        refresh();
      } catch (err) {
        alert(err.message);
      }
    }

    // Handle Delete Button Click
    if (target.classList.contains('del-btn')) {
      if (!confirm(`Delete tag "${name}"?`)) return;
      try {
        await deleteTag(id);
        refresh();
      } catch (err) {
        alert(err.message);
      }
    }
  });

  // Handle Form Submission
  $form.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await createTag({ name: $nameIn.value, color: $colorIn.value });
      $nameIn.value = ''; // Clear input
      refresh();
    } catch (err) {
      alert(err.message);
    }
  });

  // Handle Logout
  if (logoutBtn) {
    logoutBtn.addEventListener('click', logout);
  }

  // Initial Load
  refresh();
}

// Run the initialization logic
document.addEventListener('DOMContentLoaded', initTagsPage);

// Export for testing purposes
export { initTagsPage };