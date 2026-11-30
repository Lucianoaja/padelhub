// The only file that talks to the PadelHub REST API.
// Every request carries the X-Username header of the signed-in user, exactly like a Swagger UI call,
// so the web UI goes through the same role checks and the same error handling as any other client.

const SESSION_KEY = 'padelhub.user';

/** The signed-in user (id, username, fullName, role), kept for this browser tab only. */
export const session = {
  save(user) {
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(user));
  },
  user() {
    const saved = sessionStorage.getItem(SESSION_KEY);
    return saved ? JSON.parse(saved) : null;
  },
  clear() {
    sessionStorage.removeItem(SESSION_KEY);
  }
};

/**
 * Sends the user back to the sign-in page unless they are signed in with one of these roles.
 * This only decides which screens to show: the server still checks the role on every request.
 */
export function requireRole(...roles) {
  const user = session.user();
  if (!user || !roles.includes(user.role)) {
    window.location.replace('index.html');
    return null;
  }
  return user;
}

export function signOut() {
  session.clear();
  window.location.href = 'index.html';
}

/**
 * An error answer from the API. It keeps the fields of the server's ErrorResponse
 * (status, error, message, path) and, for validation errors, the message of each field.
 */
export class ApiError extends Error {
  constructor(status, body) {
    super(body.message || 'The request failed');
    this.status = status;
    this.error = body.error || '';
    this.path = body.path || '';
    this.fieldErrors = readFieldErrors(this.message);
  }
}

/**
 * GlobalExceptionHandler lists every wrong field in one message:
 *   "Invalid request: email: must be a well-formed email address; password: size must be between 6 and 100"
 * and a wrong value in the JSON body looks like: "'abc' is not a valid value for 'amount'".
 * This turns both into { email: "...", password: "..." } so each form can show the message under its field.
 */
function readFieldErrors(message) {
  const fields = {};
  const prefix = 'Invalid request: ';
  if (message.startsWith(prefix)) {
    for (const part of message.substring(prefix.length).split('; ')) {
      const colon = part.indexOf(': ');
      if (colon > 0) {
        const field = part.substring(0, colon);
        const problem = part.substring(colon + 2);
        fields[field] = fields[field] ? fields[field] + ', ' + problem : problem;
      }
    }
  }
  const wrongValue = message.match(/is not a valid value for '([\w.]+)'/);
  if (wrongValue) {
    fields[wrongValue[1]] = message;
  }
  return fields;
}

async function request(method, path, body) {
  const headers = { Accept: 'application/json' };
  const user = session.user();
  if (user) {
    headers['X-Username'] = user.username;
  }
  const options = { method, headers };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(path, options);
  } catch (networkProblem) {
    throw new ApiError(0, { message: 'Cannot reach the PadelHub server. Is the application running?' });
  }

  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch (notJson) {
      data = { message: 'The server sent an answer the app could not read' };
    }
  }
  if (!response.ok) {
    // The account was deactivated (or removed) while the user was signed in: back to the sign-in page
    if (response.status === 401 && user && !path.startsWith('/api/auth')) {
      session.clear();
      window.location.replace('index.html?expired=1');
    }
    throw new ApiError(response.status, data || {});
  }
  return data;
}

export const api = {
  get: (path) => request('GET', path),
  post: (path, body) => request('POST', path, body),
  put: (path, body) => request('PUT', path, body),
  patch: (path, body) => request('PATCH', path, body),
  delete: (path) => request('DELETE', path)
};
