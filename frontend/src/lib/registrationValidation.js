export function validateRegistration({ fullName, email, mobile }) {
  const errors = {}
  if (!fullName.trim()) errors.fullName = 'Enter your full name.'
  else if (fullName.trim().length > 120) errors.fullName = 'Use 120 characters or fewer.'
  if (!email.trim()) errors.email = 'Enter your email address.'
  else if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
    errors.email = 'Enter a valid email address.'
  }
  if (!mobile.trim()) errors.mobile = 'Enter your mobile number.'
  else if (!/^09[0-9]{9}$/.test(mobile.trim())) errors.mobile = 'Use 11 digits starting with 09.'
  return errors
}
