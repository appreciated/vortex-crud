# Slotwell

<img src="src/main/resources/static/VAADIN/branding/logo.png" width="72" alt="Slotwell logo">

A resource planning application built with Vortex Forge and jOOQ, managing appointments, rooms, and personnel with multi-tenancy.

## Public appointments

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker. From the repository root run `./gradlew :examples:slotwell:bootRun`. Open [all services of a company](http://localhost:8083/harbor/booking) or [a specific consultation](http://localhost:8083/harbor/booking?service=1) in a private window. Neither link requires a staff account. [/booking](http://localhost:8083/booking) lists the companies.

![Guest booking with a preselected service and available times](../../img/screenshot-booking.png)

Staff open a service and choose **Copy link**. Guests choose a qualified specialist and see the next days with free times; full days, closed days, absences and holidays are left out. The planner calculates the end time, assigns an available room when required, checks for conflicts again at confirmation and records the appointment on the staff calendar. Times use the server's displayed time zone. The confirmation appears on screen and is sent by email. Both contain a private link with which guests cancel their appointment and free the slot.

The example links use localhost. Other visitors need a reachable host. The demo includes seeded staff credentials and sample data. Replace these and review access controls before hosting it publicly. Guest and staff bookings share availability rules, and the database checks for room and specialist overlaps on insert and update. A conflict in a recurring series rolls back the entire series.

## Emails

Without a mail server Slotwell only logs the subjects of emails. To read them, start [Mailpit](https://mailpit.axllent.org) and connect Slotwell to it. All emails then appear at [localhost:54326](http://localhost:54326), and none leaves your computer:

```bash
./gradlew mailpit
./gradlew :examples:slotwell:bootRun --args='--spring.mail.host=localhost --spring.mail.port=54325'
```

![Form for an email template with placeholders](../../img/screenshot-slotwell-email-template.png)

Guests get an email when they book, and when their appointment is moved or cancelled. The link in it opens a page where they choose another time or cancel. The specialist gets an email for everything a guest does, but not for changes by staff. Emails are HTML. Under **Settings**, staff choose the template for each occasion and edit the texts; without a staff template, specialists get no emails.

`AppointmentMailTest` books as a guest, moves and cancels the appointment with the link, and reads all emails from Mailpit. Set `slotwell.public-url` to the address guests can reach.

## Multi-tenancy

All companies share the database, and everybody only sees the records of their own one:

- **Staff** are members of a company, with a role there. Whoever belongs to several chooses one above the menu. It stays until they sign out, and they start with the company they joined first.
- **API keys** belong to a user and always use the company that user joined first.
- **Guests** have no account. The link names the company, such as `/harbor/booking`, and the private link in the email identifies the appointment.

| Company | Booking page | Administrator | Staff | Demo API key |
| --- | --- | --- | --- | --- |
| Harbor Consulting | `/harbor/booking` | `max@mustermann.de` | `staff1@example.com` | `slotwell-demo-key-harbor` |
| Lindenhof Physiotherapy | `/lindenhof/booking` | `admin@lindenhof.example` | `staff@lindenhof.example` | `slotwell-demo-key-lindenhof` |
| Clipper Hair Studio | `/clipper/booking` | `admin@clipper.example` | `staff@clipper.example` | `slotwell-demo-key-clipper` |

`max@mustermann.de` is also a manager of Lindenhof Physiotherapy, to try switching.

The password is always `password`. `JooqTenantDataStore` applies the company to every read and write, and `CurrentCompany` tells it which one. `CompanyTest` checks that no company reaches the records of another.

### Invitations

Nobody can sign up on their own. An admin enters the email address and role of a colleague under **Settings > Invitations**, and Slotwell sends a link that is valid for seven days and works once. Whoever has no account yet chooses a password on that page. An existing account joins the company and keeps its password. Inviting the same address again replaces the earlier link, and deleting the invitation withdraws it. **Settings > Members** shows who works for the company, changes their role or removes them.

![Invitation as a new colleague sees it](../../img/screenshot-slotwell-invitation.png)

The database only stores a hash of the link. `Team` contains these rules, and `AppointmentMailTest` invites somebody with an email and accepts it.

## API

Appointments, customers, services, specialists and rooms are available through REST and GraphQL. Appointments follow the same rules as in the calendar.

```bash
curl -H 'Authorization: Bearer slotwell-demo-key-harbor' http://localhost:8083/api/rest/appointments
```

Staff create their own keys under **Settings > API Keys**.

## Customers

Everybody who books becomes a customer of the company and is recognized by their email address. The form of a customer lists their appointments. Staff choose the customer of an appointment from this list. If the customer is missing, they type the name or use the plus button and add them without leaving the appointment. The search also finds email addresses and names with typos, see `findCustomers` in `ResourcePlannerConfig`.

The form also shows when the customer last accepted the terms. Only booking online sets that, staff can't.

Deleted customers go to **Deleted customers**, where staff can restore them. Their appointments stay.

The clock in the form of a customer or appointment shows who changed it. Changes by guests are shown as made by the system, and changes through the API name the key.

## Staff access

Open [staff login](http://localhost:8083/login) with the local demo account `max@mustermann.de` and password `password`. The sample data has appointments from six weeks before to six weeks after the day on which the database was created.

![Staff calendar](../../img/screenshot-calendar-view.png)

**My appointments** shows only those of the signed-in specialist, and **Hide cancelled** leaves out cancelled ones. Users who are not linked to a specialist under **Staff** don't see the first one.

Clicking any calendar entry opens the appointment form docked beside the calendar on desktop (and as a dialog on mobile), with quick status actions and auto-calculated end times.

![Docked appointment form beside the staff calendar](../../img/screenshot-slotwell-appointment-form.png)

The search in the header, or Ctrl+K, finds customers, appointments and staff. It forgives typos in the names of customers and lists the next appointments first.

![Search panel with customers and appointments](../../img/screenshot-search.png)

The bell shows the newest notifications. **Show all** opens the page with all of them.

![Unread notifications below the bell](../../img/screenshot-notifications.png)

![All notifications of the signed-in user](../../img/screenshot-slotwell-notifications.png)

Open **Appointment load** to compare daily appointment counts and scheduled hours. Changing the week updates both charts and the totals.

![Slotwell's weekly appointment dashboard](../../img/screenshot-slotwell-dashboard.png)

Each service form includes a **Copy link** action to copy its direct guest booking URL to the clipboard.

A specialist's form holds the working hours and the services guests can book with them.

![Form of a specialist with working hours and services](../../img/screenshot-slotwell-person.png)

## Opening times

Under **Settings**, each company sets its opening days and hours. The hair studio also opens on Saturdays. Specialists and rooms have their own hours, and an appointment has to fit all of them. Closed days behave like holidays: guests see no times, staff can't plan appointments, and recurring series leave them out. Appointments that were booked before stay.

## Absences and holidays

Under **Absences and holidays**, staff see a calendar of who is away, and click a day to enter the first and last day of a vacation or sick leave. An entry without a person is a holiday for everyone and has its own color. The sample data contains the public holidays of all of Germany. Guests are offered no times on these days, and staff can't plan appointments there either. A recurring series leaves these days out.

Appointments that were booked before stay in the calendar, and a notification says how many have to be moved or cancelled.

## Features

- **Appointments**: Scheduling with conflict detection
- **Rooms**: Resource management with capacity
- **Persons**: Staff/Service provider management
- **Services**: Appointment types with duration and pricing

## Database Schema

Core tables: `company`, `customer`, `appointment`, `appointment_type`, `room`, `person`, `person_appointment_type`, `absence`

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
