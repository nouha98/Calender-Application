import { getToken } from './api.js';
if (!getToken()) location.href = '/views/login.html';
