from flask import Flask, jsonify, request
from app.services.generator import generate_password

app = Flask(__name__)

@app.route('/generate', methods=['POST'])
def generate():
    data = request.get_json()
    length = data.get('length', 12)
    password = generate_password(length)
    return jsonify({'password': password})
    


if __name__ == '__main__':
    app.run(debug=True)