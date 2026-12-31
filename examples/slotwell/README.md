# Slotwell

<img src="src/main/resources/static/VAADIN/branding/logo.png" width="72" alt="Slotwell logo">

A resource planning application built with Vortex Forge and jOOQ, managing appointments, rooms, and personnel.

## Public appointments

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker. From the repository root run `./gradlew :examples:slotwell:bootRun`. Open [all services](http://localhost:8083/booking) or [a specific consultation](http://localhost:8083/booking?service=1) in a private window. Neither link requires a staff account.

![Guest booking with a preselected service and available times](../../img/screenshot-booking.png)

Staff can open **Booking links** and choose **Copy link** beside a service. Guests choose a qualified specialist, a date and a time. The planner calculates the end time, assigns an available room when required, checks for conflicts again at confirmation and records the appointment on the staff calendar. Times use the server's displayed time zone. The confirmation appears on screen and is sent by email. Both contain a private link with which guests cancel their appointment and free the slot.

The example links use localhost. Other visitors need a reachable host. The demo includes seeded staff credentials and sample data. Replace these and review access controls before hosting it publicly. Guest and staff bookings share availability rules, and the database checks for room and specialist overlaps on insert and update. A conflict in a recurring series rolls back the entire series.

## Emails

Without a mail server Slotwell only logs the subjects of emails. To read them, start [Mailpit](https://mailpit.axllent.org) and connect Slotwell to it. All emails then appear at [localhost:54326](http://localhost:54326), and none leaves your computer:

```bash
./gradlew mailpit
./gradlew :examples:slotwell:bootRun --args='--spring.mail.host=localhost --spring.mail.port=54325'
```

![Form for an email template with placeholders](../../img/screenshot-slotwell-email-template.png)

Guests get an email when they book, and when their appointment is moved or cancelled. The link in it opens a page where they choose another time or cancel. The specialist gets an email for everything a guest does, but not for changes by staff. Emails are HTML. Staff edit the texts under **Email Templates** and choose the templates under **Settings**; without a staff template, specialists get no emails.

`AppointmentMailTest` books as a guest, moves and cancels the appointment with the link, and reads all emails from Mailpit. Set `slotwell.public-url` to the address guests can reach.

## Staff access

Open [staff login](http://localhost:8083/login) with the local demo account `max@mustermann.de` and password `password`. The calendar initially opens on the seeded appointments. Select **Today** and navigate to the booked day to see new appointments.

![Staff calendar](../../img/screenshot-calendar-view.png)

Clicking any calendar entry opens the appointment form docked beside the calendar on desktop (and as a dialog on mobile), with quick status actions and auto-calculated end times.

![Docked appointment form beside the staff calendar](../../img/screenshot-slotwell-appointment-form.png)

Open **Appointment load** to compare daily appointment counts and scheduled hours. Changing the week updates both charts and the totals.

![Slotwell's weekly appointment dashboard](../../img/screenshot-slotwell-dashboard.png)

Each service form includes a **Copy link** action to copy its direct guest booking URL to the clipboard.

A specialist's form holds the working hours and the services guests can book with them.

![Form of a specialist with working hours and services](../../img/screenshot-slotwell-person.png)

## Absences and holidays

Under **Absences and holidays**, staff enter the first and last day of a vacation or sick leave. An entry without a person is a holiday for everyone. Guests are offered no times on these days, and staff can't plan appointments there either. A recurring series leaves these days out.

Appointments that were booked before stay in the calendar, and a notification says how many have to be moved or cancelled.

## Features

- **Appointments**: Scheduling with conflict detection
- **Rooms**: Resource management with capacity
- **Persons**: Staff/Service provider management
- **Services**: Appointment types with duration and pricing

## Database Schema

Core tables: `appointment`, `appointment_type`, `room`, `person`, `person_appointment_type`, `absence`

## Missing Features in Core

The following features are currently missing in the Vortex Forge core but would greatly benefit this demo:

- **Calendar Resource View**: Support for "Scheduler" views (Timeline with resources on Y-axis) to easily visualize Room or Person availability side-by-side.
- **Field Dependency/Calculation**: Native support for auto-calculating field values (e.g., updating 'End Time' automatically based on 'Start Time' and selected 'Service Duration').

## High Priority Tasks

Features that would be expected in a full implementation:

- **Reminders** by email before an appointment.
- **Drag-and-Drop Rescheduling**: Full interaction support on the calendar.
- **Irregular working hours**, such as a different closing time on Fridays.

## Technology

- jOOQ
- PostgreSQL
- Spring Boot
- Java 25
