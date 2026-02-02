from flask import Flask, jsonify, request
from app.services.generator import generate_password
from app.services.analyzer import check_password_strength

app = Flask(__name__)

@app.route('/generate', methods=['POST'])
def generate():
    data = request.get_json()
    length = data.get('length', 12)
    password = generate_password(length)
    return jsonify({'password': password})
    

@app.route('/analyze', methods=['POST'])
def analyze():
    data = request.get_json()
    password = data.get('password', '')
    result = check_password_strength(password)
    return jsonify(result)


if __name__ == '__main__':
    app.run(debug=True)