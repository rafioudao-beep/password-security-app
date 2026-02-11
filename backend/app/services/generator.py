import secrets
import string

def generate_password(length=12):
   
    if length < 4:
        raise ValueError("Minimum 4 caractères.")
    
    characters = string.ascii_letters + string.digits + string.punctuation
    
    while True:
        password = ''.join(secrets.choice(characters) for _ in range(length))
        if (any(c.islower() for c in password) 
            and any(c.isupper() for c in password) 
            and any(c.isdigit() for c in password) 
            and any(c in string.punctuation for c in password)):
            break
        
    return password



for _ in range(5):
    print(generate_password(16))
    
for _ in range(5):
    print(generate_password(12))