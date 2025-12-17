
# Calender Application

This project is a full-stack calendar application with a Spring Boot backend and a vanilla JavaScript frontend. It allows users to manage their events, share calendars, and receive notifications.

## Features

### User Management
- **Authentication**: Users can register, log in, and log out.
- **Password Management**: Users can change their password.

### Calendar and Event Management
- **Multiple Calendar Views**: Supports monthly, weekly, and daily views.
- **Event Creation**: Create events with a title, description, start/end times, and location.
- **Event Modification**: Edit and delete existing events.
- **Recurring Events**: Set events to repeat daily, weekly, or monthly.
- **Event Tagging**: Organize events with custom tags.
- **Event Filtering**: Filter events by recurrence.

### Collaboration and Sharing
- **Event Sharing**: Share events with other users via a link.
- **Calendar Sharing**: Share your entire calendar with other users, see their availability, and manage shared calendar invitations.
- **Collaborators**: Invite other users to collaborate on events.

### User Experience
- **Notifications**: Receive browser notifications for upcoming events.
- **Time Zone Support**: Set a preferred time zone for events.
- **Modern UI**: A user-friendly and aesthetically pleasing interface.

## System Architecture

The application is divided into two main components:
- **`calender-service`**: A Spring Boot application that serves as the backend API.
- **`calender-tool`**: A vanilla JavaScript single-page application for the frontend.

## Setup and Configuration

### Prerequisites

- **Java Development Kit (JDK) 17**: Make sure you have JDK 17 installed. You can download it from [Oracle](https://www.oracle.com/java/technologies/javase/jdk17-archive-downloads.html) or use a version manager like SDKMAN.
- **Node.js and npm**: The frontend requires Node.js. You can download it from [here](https://nodejs.org/).

### Backend Setup (`calender-service`)

1.  **Navigate to the backend directory**:
    ```bash
    cd calender-service
    ```

2.  **Run the application using Gradle**:
    ```bash
    ./gradlew bootRun
    ```
    On Windows, use:
    ```bash
    gradlew.bat bootRun
    ```

The backend will be running on `http://localhost:8080`.

### Frontend Setup (`calender-tool`)

1.  **Navigate to the frontend directory**:
    ```bash
    cd calender-tool
    ```

2.  **Install dependencies**:
    ```bash
    npm install
    ```

3.  **Run the development server**:
    ```bash
    npm run dev
    ```

The frontend will be accessible at `http://localhost:5173`.

## Running Tests

### Backend Tests

To run the backend tests, navigate to the `calender-service` directory and run:

```bash
./gradlew test
```

### Frontend Tests

To run the frontend tests, navigate to the `calender-tool` directory and run:
```bash
npm test
```
